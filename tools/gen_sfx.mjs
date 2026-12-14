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

/** Lays notes out on a timeline. Each entry is [startSeconds, noteOptions]. */
function mix(entries) {
  const rendered = entries.map(([start, opts]) => [Math.floor(start * SAMPLE_RATE), note(opts)]);
  const length = Math.max(...rendered.map(([offset, data]) => offset + data.length));
  const out = new Float32Array(length);
  for (const [offset, data] of rendered) {
    for (let i = 0; i < data.length; i++) out[offset + i] += data[i];
  }
  return out;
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
};

mkdirSync(OUT_DIR, { recursive: true });
for (const [name, samples] of Object.entries(sounds)) {
  const file = join(OUT_DIR, `${name}.wav`);
  writeFileSync(file, toWav(samples));
  console.log(`${name}.wav  ${(samples.length / SAMPLE_RATE).toFixed(2)}s`);
}
