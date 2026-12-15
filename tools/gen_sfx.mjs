// Generates the game's sound effects as small 16-bit mono WAV files.
// Run from the repo root:  node tools/gen_sfx.mjs
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const SAMPLE_RATE = 22050;
const OUT_DIR = join(dirname(fileURLToPath(import.meta.url)), '..', 'app', 'src', 'main', 'res', 'raw');

/** One note: a decaying tone that can slide in pitch. */
function note({ freq, to = freq, dur, vol = 0.5, shape = 'sine', attack = 0.004, harmonics = 0.25 }) {
  const n = Math.floor(dur * SAMPLE_RATE);
  const out = new Float32Array(n);
  let phase = 0;
  for (let i = 0; i < n; i++) {
    const t = i / n;
    const f = freq + (to - freq) * t;
    phase += (2 * Math.PI * f) / SAMPLE_RATE;
    let s = Math.sin(phase);
    if (shape === 'square') s = Math.sign(s) * 0.6;
    if (shape === 'triangle') s = (2 / Math.PI) * Math.asin(s);
    s += harmonics * Math.sin(phase * 2) + harmonics * 0.4 * Math.sin(phase * 3);
    const env = Math.min(1, i / (attack * SAMPLE_RATE)) * Math.pow(1 - t, 2.2);
    out[i] = s * env * vol;
  }
  return out;
}

/** Lays notes out on a timeline. Each entry is [startSeconds, noteOptions or already-rendered samples]. */
function mix(entries) {
  const rendered = entries.map(([start, part]) => [
    Math.floor(start * SAMPLE_RATE),
    part instanceof Float32Array ? part : note(part),
  ]);
  const length = Math.max(...rendered.map(([offset, data]) => offset + data.length));
  const out = new Float32Array(length);
  for (const [offset, data] of rendered) {
    for (let i = 0; i < data.length; i++) out[offset + i] += data[i];
  }
  return out;
}

/** Seeded random numbers in [0, 1) (mulberry32), so every run writes byte-identical files. */
function rng(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = Math.imul(a ^ (a >>> 15), a | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/** White noise in [-1, 1] from a fixed seed. */
function noise(dur, seed) {
  const rand = rng(seed);
  const out = new Float32Array(Math.floor(dur * SAMPLE_RATE));
  for (let i = 0; i < out.length; i++) out[i] = rand() * 2 - 1;
  return out;
}

/** A value that is either a constant or a function of time in seconds. */
const at = (value, s) => (typeof value === 'function' ? value(s) : value);

/**
 * Resonant state-variable filter that stays stable while its cutoff moves.
 * `cutoff` (Hz) and `q` may be functions of time; `mode` is 'low', 'band' (unity gain at the centre) or 'high'.
 */
function filter(input, { cutoff, q = 0.707, mode = 'low' }) {
  const out = new Float32Array(input.length);
  let ic1 = 0, ic2 = 0;
  for (let i = 0; i < input.length; i++) {
    const s = i / SAMPLE_RATE;
    const g = Math.tan((Math.PI * Math.min(at(cutoff, s), SAMPLE_RATE * 0.45)) / SAMPLE_RATE);
    const k = 1 / at(q, s);
    const a1 = 1 / (1 + g * (g + k)), a2 = g * a1, a3 = g * a2;
    const v3 = input[i] - ic2;
    const v1 = a1 * ic1 + a2 * v3;
    const v2 = ic2 + a2 * ic1 + a3 * v3;
    ic1 = 2 * v1 - ic1;
    ic2 = 2 * v2 - ic2;
    out[i] = mode === 'low' ? v2 : mode === 'band' ? k * v1 : input[i] - k * v1 - v2;
  }
  return out;
}

/** A tone whose pitch follows freqAt(seconds). `partials` lists [frequencyRatio, amplitude] pairs. */
function osc(dur, freqAt, partials = [[1, 1]]) {
  const out = new Float32Array(Math.floor(dur * SAMPLE_RATE));
  let phase = 0;
  for (let i = 0; i < out.length; i++) {
    const f = freqAt(i / SAMPLE_RATE);
    phase += (2 * Math.PI * f) / SAMPLE_RATE;
    for (const [ratio, amp] of partials) {
      // Partials fade out as they near the Nyquist limit, so a rising sweep never aliases.
      const room = 1 - Math.min(1, Math.max(0, (f * ratio - 0.35 * SAMPLE_RATE) / (0.1 * SAMPLE_RATE)));
      out[i] += amp * room * Math.sin(phase * ratio);
    }
  }
  return out;
}

/** Multiplies samples in place by envAt(seconds) and returns them. */
function shape(samples, envAt) {
  for (let i = 0; i < samples.length; i++) samples[i] *= envAt(i / SAMPLE_RATE);
  return samples;
}

/** Smooth 0 -> 1 between a and b seconds. */
function rise(s, a, b) {
  const x = Math.min(1, Math.max(0, (s - a) / (b - a)));
  return x * x * (3 - 2 * x);
}

/** 1 until a, then a curved drop to 0 at b (a higher power drops sooner). */
function fall(s, a, b, power = 2) {
  const x = Math.min(1, Math.max(0, (s - a) / (b - a)));
  return Math.pow(1 - x, power);
}

/** Last step for layered sounds: short fades so the edges never click, then scale the loudest sample to `peak`. */
function finish(samples, { peak, fadeIn = 0.002, fadeOut = 0.02 }) {
  const nIn = fadeIn * SAMPLE_RATE, nOut = fadeOut * SAMPLE_RATE;
  let max = 0;
  for (let i = 0; i < samples.length; i++) {
    samples[i] *= Math.min(1, i / nIn, (samples.length - 1 - i) / nOut);
    max = Math.max(max, Math.abs(samples[i]));
  }
  for (let i = 0; i < samples.length; i++) samples[i] *= peak / max;
  return samples;
}

function toWav(samples) {
  const data = Buffer.alloc(samples.length * 2);
  for (let i = 0; i < samples.length; i++) {
    const clipped = Math.max(-1, Math.min(1, samples[i]));
    data.writeInt16LE(Math.round(clipped * 32767), i * 2);
  }
  const header = Buffer.alloc(44);
  header.write('RIFF', 0);
  header.writeUInt32LE(36 + data.length, 4);
  header.write('WAVE', 8);
  header.write('fmt ', 12);
  header.writeUInt32LE(16, 16); // PCM chunk size
  header.writeUInt16LE(1, 20); // PCM
  header.writeUInt16LE(1, 22); // mono
  header.writeUInt32LE(SAMPLE_RATE, 24);
  header.writeUInt32LE(SAMPLE_RATE * 2, 28); // byte rate
  header.writeUInt16LE(2, 32); // block align
  header.writeUInt16LE(16, 34); // bits per sample
  header.write('data', 36);
  header.writeUInt32LE(data.length, 40);
  return Buffer.concat([header, data]);
}

// Note frequencies (Hz)
const C5 = 523.25, E5 = 659.25, G5 = 783.99, A5 = 880.0, C6 = 1046.5, E6 = 1318.5, G6 = 1568.0, C7 = 2093.0;
const C3 = 130.81, F4 = 349.23, D5 = 587.33, F5 = 698.46, D6 = 1174.66, A6 = 1760.0, D7 = 2349.32, E7 = 2637.02;

/** Shipping a model: a filtered-noise rocket rumble that swells under a rising whoosh, then fades away. */
function launch() {
  const dur = 1.6;
  const flutter = (s) => 1 + 0.12 * Math.sin(2 * Math.PI * 6.3 * s) * Math.sin(2 * Math.PI * 2.2 * s + 1.3);
  const rumble = finish(
    filter(filter(noise(dur, 11), { cutoff: (s) => 160 + 300 * rise(s, 0, 0.7), q: 0.9 }), { cutoff: 520, q: 0.6 }),
    { peak: 1 },
  );
  // Gentle saturation thickens the roar and tames the noise's spikes, so it can sit louder without clipping.
  const roar = shape(rumble.map((x) => Math.tanh(2 * x)), (s) => rise(s, 0, 0.55) * fall(s, 0.7, dur, 1.6) * flutter(s));
  const whoosh = shape(
    finish(filter(noise(dur, 12), { mode: 'band', cutoff: (s) => 260 * Math.pow(7, rise(s, 0.1, 1.45)), q: 1.4 }), { peak: 1 }),
    (s) => 1.5 * rise(s, 0.15, 0.85) * fall(s, 0.9, 1.55, 1.5),
  );
  // A last gentle low-pass keeps the top end soft; the high-pass drops sub-audio drift no speaker can play.
  const body = filter(filter(mix([[0, roar], [0, whoosh]]), { cutoff: 2400, q: 0.6 }), { mode: 'high', cutoff: 35 });
  return finish(body, { peak: 0.85, fadeIn: 0.01, fadeOut: 0.08 });
}

/** Paradigm shift: a detuned sweep climbing three octaves under a quickening sparkle, blooming into a bright chord. */
function warp() {
  const dur = 1.8, land = 1.2; // the sweep lands on C6 at `land` seconds
  const pitch = (s) => C3 * Math.pow(8, Math.pow(Math.min(s, land) / land, 1.4));
  // A main voice plus two quieter, unevenly detuned ones: a gentle chorus that never fully cancels out.
  const voices = [[1, 1], [0.9945, 0.3], [1.0065, 0.3]];
  const sweep = shape(
    filter(
      mix(voices.map(([d, g]) => [0, osc(land + 0.25, (s) => pitch(s) * d, [[1, g], [2, 0.35 * g], [3, 0.15 * g]])])),
      { cutoff: (s) => Math.min(5000, pitch(s) * 4) },
    ),
    (s) => 0.3 * (0.4 + 0.6 * rise(s, 0, land)) * rise(s, 0, 0.12) * fall(s, land - 0.05, land + 0.25),
  );
  // A pentatonic run whose notes come faster and faster as the sweep climbs.
  const run = [C5, D5, E5, G5, A5, C6, D6, E6, G6, A6, C7];
  const sparkle = mix(
    run.map((freq, k) => [0.2 + 0.95 * (1 - Math.pow(1 - k / run.length, 1.7)), { freq, dur: 0.14, vol: 0.15, harmonics: 0.1 }]),
  );
  // The bloom: a rolled C major chord. Each note carries a quieter, slightly sharp twin that beats against it
  // at its own rate, so the chord shimmers without ever pulsing in unison.
  const bloom = shape(
    mix(
      [C6, E6, G6, C7].map((f, k) => {
        const start = land - 0.03 + k * 0.025;
        const beat = 2.3 + 0.8 * k;
        return [start, osc(dur - start, () => f, [[1, 1], [2, 0.08], [(f + beat) / f, 0.45]])];
      }),
    ),
    (s) => 0.24 * rise(s, land - 0.05, land + 0.12) * fall(s, land + 0.12, dur, 1.8),
  );
  const air = shape(filter(noise(dur, 21), { mode: 'band', cutoff: 3500, q: 0.7 }), (s) => 0.08 * rise(s, land - 0.1, land + 0.1) * fall(s, land + 0.1, dur));
  return finish(mix([[0, sweep], [0, sparkle], [0, bloom], [0, air]]), { peak: 0.75, fadeOut: 0.05 });
}

/** A permanent perk: a warm bell-like chime, F5 then an A5 + C6 pair over a soft F4 hum. */
function perk() {
  const bell = (start, freq, dur, vol) => [
    [start, { freq, dur, vol, harmonics: 0.12 }],
    [start, { freq: freq * 2.76, dur: 0.05, vol: vol * 0.15, harmonics: 0 }], // the strike's metallic glint
  ];
  return finish(
    mix([
      ...bell(0, F5, 0.5, 0.34),
      ...bell(0.11, A5, 0.39, 0.2),
      ...bell(0.11, C6, 0.39, 0.32),
      [0, { freq: F4, dur: 0.5, vol: 0.1, harmonics: 0, attack: 0.02 }],
    ]),
    { peak: 0.62 },
  );
}

/** Rapid taps on a running machine: a tiny soft zip, short and quiet enough to repeat five times a second. */
function rush() {
  const dur = 0.12;
  const zip = shape(
    filter(noise(dur, 31), { mode: 'band', cutoff: (s) => 900 * Math.pow(2.6, Math.min(1, s / 0.06)), q: 3 }),
    (s) => 0.35 * rise(s, 0, 0.004) * fall(s, 0.004, dur, 3),
  );
  const blip = note({ freq: 1100, to: 1800, dur: 0.045, vol: 0.5, harmonics: 0.05, attack: 0.002 });
  return finish(filter(mix([[0, blip], [0, zip]]), { cutoff: 4500 }), { peak: 0.25, fadeOut: 0.01 });
}

/** Parameters landing in the counter: six quick tinkles in a fixed pseudo-random pattern. */
function coins() {
  const dur = 0.45;
  const rand = rng(7);
  const pitches = [G6, A6, C7, D7, E7];
  const entries = [];
  let t = 0;
  for (let k = 0; k < 6; k++) {
    const freq = pitches[Math.floor(rand() * pitches.length)];
    const vol = 0.24 + 0.08 * rand();
    const ring = k === 5 ? dur - t : 0.1; // the last tinkle rings out to the end
    entries.push([t, { freq, dur: ring, vol, harmonics: 0.06 }], [t, { freq: freq * 2.76, dur: 0.03, vol: vol * 0.2, harmonics: 0 }]);
    t += 0.045 + 0.03 * rand();
  }
  return finish(mix(entries), { peak: 0.36 });
}

const sounds = {
  // Starting a training run: a soft key press.
  sfx_tap: mix([[0, { freq: 720, to: 980, dur: 0.06, vol: 0.45, shape: 'triangle' }]]),
  // Buying hardware: a quick two-note confirm.
  sfx_buy: mix([
    [0.0, { freq: C5, dur: 0.08, vol: 0.4 }],
    [0.06, { freq: G5, dur: 0.12, vol: 0.4 }],
  ]),
  // Research or a new hire: a rising triad.
  sfx_upgrade: mix([
    [0.0, { freq: C5, dur: 0.1, vol: 0.38 }],
    [0.07, { freq: E5, dur: 0.1, vol: 0.38 }],
    [0.14, { freq: G5, dur: 0.1, vol: 0.38 }],
    [0.21, { freq: C6, dur: 0.22, vol: 0.4 }],
  ]),
  // A viral moment appears: a sparkle.
  sfx_event: mix([
    [0.0, { freq: C7, dur: 0.07, vol: 0.28 }],
    [0.06, { freq: G6, dur: 0.07, vol: 0.28 }],
    [0.12, { freq: C7, dur: 0.07, vol: 0.28 }],
    [0.18, { freq: E6, to: C7, dur: 0.2, vol: 0.3 }],
  ]),
  // Collecting a viral moment: a bright run upward.
  sfx_bonus: mix([
    [0.0, { freq: G5, dur: 0.09, vol: 0.36 }],
    [0.06, { freq: C6, dur: 0.09, vol: 0.36 }],
    [0.12, { freq: E6, dur: 0.09, vol: 0.36 }],
    [0.18, { freq: G6, dur: 0.3, vol: 0.4 }],
  ]),
  // Achievement unlocked: a short fanfare.
  sfx_achievement: mix([
    [0.0, { freq: G5, dur: 0.12, vol: 0.36, shape: 'triangle' }],
    [0.1, { freq: G5, dur: 0.08, vol: 0.3, shape: 'triangle' }],
    [0.18, { freq: C6, dur: 0.14, vol: 0.38, shape: 'triangle' }],
    [0.3, { freq: E6, dur: 0.4, vol: 0.4, shape: 'triangle' }],
    [0.3, { freq: G5, dur: 0.4, vol: 0.2 }],
  ]),
  // Shipping a model: a long launch sweep with a chord on top.
  sfx_prestige: mix([
    [0.0, { freq: 180, to: 1400, dur: 0.7, vol: 0.34, shape: 'triangle', attack: 0.05 }],
    [0.45, { freq: C5, dur: 0.6, vol: 0.26 }],
    [0.5, { freq: E5, dur: 0.6, vol: 0.26 }],
    [0.55, { freq: G5, dur: 0.6, vol: 0.26 }],
    [0.6, { freq: C6, dur: 0.8, vol: 0.3 }],
    [0.6, { freq: A5, dur: 0.5, vol: 0.1 }],
  ]),
  // Shipping a model (the launch itself): a rocket lift-off.
  sfx_launch: launch(),
  // A paradigm shift: a warp sweep into a bright bloom.
  sfx_warp: warp(),
  // Unlocking a permanent perk: a warm chime.
  sfx_perk: perk(),
  // Each rapid tap on a running machine: a tiny zip.
  sfx_rush: rush(),
  // Parameters landing in the counter: coin tinkles.
  sfx_coins: coins(),
};

mkdirSync(OUT_DIR, { recursive: true });
for (const [name, samples] of Object.entries(sounds)) {
  const file = join(OUT_DIR, `${name}.wav`);
  writeFileSync(file, toWav(samples));
  const peak = samples.reduce((max, s) => Math.max(max, Math.abs(s)), 0);
  console.log(`${name}.wav  ${(samples.length / SAMPLE_RATE).toFixed(2)}s  peak ${peak.toFixed(2)}`);
}
