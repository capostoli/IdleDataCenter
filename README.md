# Idle Data Center

An idle game for Android where you run an AI lab. Start with one gaming laptop fine-tuning a spam
filter, collect parameters, and scale all the way up to a Dyson swarm training a superintelligence.

Built with Kotlin and Jetpack Compose. No ads, no network access, no permissions.

<p>
  <img src="docs/screenshots/lab.png" width="19%" alt="The lab: goals, compute running training jobs, and a rushed machine" />
  <img src="docs/screenshots/details.png" width="19%" alt="The details sheet for one kind of compute" />
  <img src="docs/screenshots/release.png" width="19%" alt="Shipping the model for citations, and perks to spend them on" />
  <img src="docs/screenshots/launch.png" width="19%" alt="The rocket launch that plays when a model ships" />
  <img src="docs/screenshots/journal.png" width="19%" alt="The lab journal" />
</p>

## How it plays

- **Train.** Tap a piece of compute to start a training run. When it finishes you collect parameters.
  Once someone runs it for you, tapping it **rushes** it instead: double speed for a few seconds.
- **Scale.** Spend parameters on more compute. There are ten tiers, from a Gaming Laptop to a
  Dyson Swarm. Owning 25, 50, 100, 200... of one tier doubles its training speed each time, and
  reaching a threshold on *every* tier doubles all output.
- **Automate.** Hire a team member for a tier and it trains on its own, including while the game
  is closed (up to 24 hours, longer with the Night Shift perk).
- **Research.** 35 one-off breakthroughs multiply the output of a tier, or of the whole lab.
- **Catch viral moments.** Every couple of minutes a bonus pops up for a few seconds. Tap it for a
  Hype Cycle (×7 parameters), an Overclock (×3 speed) or a Compute Grant (instant parameters).
- **Ship the model.** Reset the lab in exchange for citations. Each citation is a permanent +2% to
  all output, so every new lab grows faster than the last. Citations grow with the fourth root of
  everything you have ever trained, and the Release tab tells you when shipping would at least
  double your output (about 30 minutes into a first lab).
- **Spend citations on perks.** Eight permanent lab perks (more output, a head start, cheaper
  hires, bigger goal rewards, more viral moments, a longer night shift, a team that stays hired,
  and Procurement, which hires and researches for you). Spending citations never lowers their
  output bonus.
- **Chase goals.** Three at a time at the top of the Lab, each paying a reward when you claim it.
  Don't like one? Swap it for another, once every five minutes.
- **Come back daily.** A seven-day grant ladder, with a Hype Cycle on day 7.
- **Train a superintelligence.** Once you own a Dyson Swarm, the final project appears. Finishing
  it ends the game's story and offers a **Paradigm Shift**: start over from one laptop, without
  citations or perks, for permanent insights that make every later ship earn more citations.
  The simulated player reaches the ending in about six and a half hours of active play, and the
  next one in under two and a half.
- **Collect achievements.** 48 of them, each worth a permanent +1%.

A news ticker, eras that tint the header as your lab grows, a line of story for each new kind of
compute, a lab journal that keeps them all, and one-time tips keep the lab talking back to you.
Parameters fly into the counter when you claim them, a rocket launches when you ship, and the
stars streak past when a new paradigm begins (all of it switched off by Reduce motion, or by
turning off animations on the phone). Every kind of compute, perk and boost has its own 3D icon,
26 in all, modelled and rendered in Blender (see [art/](art/)).

Also included: buy ×1 / ×10 / ×100 / NEXT (to the next speed milestone) / MAX, hold a Buy button
to keep buying, buy all research and hire everyone in one tap, "in 45s" on anything you are
saving for, a details sheet for every kind of compute (tap its name), an income chart and a
breakdown of who earns what, sound effects, haptics, scientific notation, TalkBack labels, a
layout that stays readable on tablets, and autosave.

## Build and run

You need JDK 17 or newer and the Android SDK with platform `android-37.2` and build tools `36.0.0`.
Android Studio installs both; so does the command-line `sdkmanager`.

Point Gradle at your SDK by creating `local.properties` in the repo root:

```properties
sdk.dir=/path/to/Android/Sdk
```

Then, with a device or emulator connected:

```bash
./gradlew installDebug        # build and install the debug APK
./gradlew testDebugUnitTest   # run the unit tests
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Debug builds show a **Developer tools** card under More → Settings with buttons to grant parameters,
trigger a viral moment and preview the paradigm warp, which makes it quick to reach the late game
while testing.

### Running on an emulator from the command line

```bash
sdkmanager "platform-tools" "emulator" "platforms;android-37.2" "build-tools;36.0.0" \
           "system-images;android-36;google_apis;x86_64"
avdmanager create avd -n IdleDataCenter_Pixel8 -d pixel_8 \
           -k "system-images;android-36;google_apis;x86_64"
emulator -avd IdleDataCenter_Pixel8
```

## Project layout

```
app/src/main/java/com/idledatacenter/app/
  game/         Game rules. Pure Kotlin, no Android imports, fully unit tested.
    Definitions.kt   Compute tiers, upgrades, achievements and balance constants
    GameState.kt     Everything that gets saved
    GameEngine.kt    Costs, training runs, multipliers, offline progress, prestige, events,
                     perks, the final project and paradigm shifts
    Goals.kt, Perks.kt, Daily.kt, News.kt   Goals, citation perks, the daily grant, headlines
    Formatting.kt    1234567 -> "1.23M"
  data/         Save file encoding (JSON in SharedPreferences)
  audio/        Sound effect playback
  ui/           Compose screens: Lab, Research, Team, Release, More; Effects.kt (particles),
                Celebrations.kt (launch and warp scenes), DetailSheet.kt
  GameViewModel.kt   Runs the engine every frame and publishes UI snapshots
app/src/test/   Unit tests for the engine, formatting and save format, plus BalanceTest,
                which plays the game with a simulated player and prints a pacing report
tools/gen_sfx.mjs    Generates the sound effects (node tools/gen_sfx.mjs)
art/build_icons.py   Models and renders the 3D icons in Blender (see art/README.md)
```

All of the balance lives in `Definitions.kt`, so tuning the game is a matter of editing numbers
in one file.

Settings can copy your save as text, to keep it safe or move it to another phone.

See [CHANGELOG.md](CHANGELOG.md) for what changed in each round of playtesting.

## License

The code is MIT. See [LICENSE](LICENSE).

Third-party assets:

- [Space Grotesk](https://github.com/floriankarsten/space-grotesk) by The Space Grotesk Project
  Authors, under the SIL Open Font License 1.1 ([licenses/SpaceGrotesk-OFL.txt](licenses/SpaceGrotesk-OFL.txt)).
