# Hiit Me Daddy

HIIT interval timer for Android phones with a Wear OS companion (built for Galaxy Watch4/5).
Bells play through the phone's headphones; the watch records heart rate, steps and step-based
distance; every workout is saved with a heart-rate chart over its intervals.

The plan is in [PROJECT_SETUP.md](PROJECT_SETUP.md); the screens follow `Hiit Me Daddy app mockups.html`.

## Modules

| Module | What it is |
|---|---|
| `core/model` | Pure Kotlin. `Preset`, `IntervalStep`, `Workout`… and `Preset.toIntervals()` (simple builder and custom-list expansion with the skip-rest rules), formatting, HR zones, per-interval stats. |
| `core/timer` | Pure Kotlin. `TimerSession` (immutable engine: pause/resume/skip/end/resync on a monotonic clock), exact cue scheduling (`cuesBetween`), and `TimerRunner` that drives it with coroutines. Used by both apps. |
| `core/sync` | Data Layer paths, capability names and the JSON messages exchanged by phone and watch. |
| `data` | Room database (presets, workouts, phase segments, HR and step samples), repositories, DataStore settings. Merges the watch upload into the phone's record of the same session. |
| `app` | Phone app: Compose + Material 3, Hilt, foreground service with audio cues, Data Layer listener. |
| `wear` | Watch app: Compose for Wear OS (Material 3), Health Services exercise session, Ongoing Activity, haptics. |

Both apps use `applicationId = com.hiitmedaddy.app` (required for the Wearable Data Layer).

## How the two devices work together

- Both run the same timer engine on the same interval list. A workout starts on either device; the
  starter sends a `Start` message with the full list and a timer snapshot, and the other device joins.
  Starting on the phone also opens the watch app (`RemoteActivityHelper`).
- Pause/resume/skip/end send an `Update` with the sender's snapshot; the receiver re-anchors to it,
  compensating for message transit time. No per-second sync traffic.
- The watch sends live HR/steps/distance once a second. At the end it queues the full sample set
  as a file and streams it to the phone over a `ChannelClient`; the file is deleted only after the
  phone acknowledges it, so watch-only workouts sync later.
- Presets (and the phone's stride calibration and distance units) reach the watch as a DataItem, so
  the watch can start workouts without the phone.
- Without a watch the phone runs timer + bells only; without the phone the watch runs timer +
  haptics + sensors.

## Building

Requirements: Android Studio (current stable), JDK 21 (bundled with Android Studio).

```
./gradlew :app:assembleDebug :wear:assembleDebug
./gradlew :core:model:test :core:timer:test :core:sync:test :data:testDebugUnitTest :app:testDebugUnitTest
```

- `compileSdk` is 37.1 because the current Compose / Wear Compose / AndroidX releases require it;
  `targetSdk` is 36. The SDK platform downloads automatically on first build.
- Phone `minSdk` 26, watch `minSdk` 33 (Wear OS 4).
- Release builds are minified and, for convenience, signed with the debug key — replace
  `signingConfig` in `app/build.gradle.kts` and `wear/build.gradle.kts` with your own keystore before
  publishing.

## Running

1. Phone: run the `app` configuration on a phone or emulator.
2. Watch: run the `wear` configuration on a Wear OS emulator or the Galaxy Watch (see section 10 of
   PROJECT_SETUP.md for wireless debugging). Pair phone and watch emulators with
   *Device Manager → Pair Wearable*.
3. Health Services on the emulator can produce synthetic heart rate and steps
   (`adb shell am broadcast -a "whs.USE_SYNTHETIC_PROVIDERS" com.google.android.wearable.healthservices`,
   then e.g. `whs.synthetic.user.START_RUNNING`).

## Notes and deviations from the plan

- **Sounds** are synthesized by `tools/generate_sounds.py` (royalty-free, self-made) and stored as
  WAV — no OGG encoder was available. Run the script again to tweak them. Three bell styles:
  classic, boxing, soft chime.
- **Charts** are drawn with a Compose `Canvas` (HR line over coloured interval bands) instead of Vico,
  to match the mockup exactly with no extra dependency.
- **Images** are copied into app storage at ≤512 px. Unused image files aren't cleaned up yet.
- **Tile** and **Health Connect** are v2 items and not included.
- The watch asks for a second tap to end a workout, to avoid ending it by accident mid-exercise.
