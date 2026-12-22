# Hiit Me Daddy — Project Setup

> App name: **Hiit Me Daddy**
> Package / applicationId: `com.hiitmedaddy.app` (shared by phone and watch apps)
> Platforms: Android phone app + Wear OS watch app
> Status: **Final v1 plan** — all questions answered
>
> **Target hardware:** Samsung Galaxy Watch4 / Watch5 (Wear OS) + Android phone with Bluetooth headphones. Keep the watch updated to the latest One UI Watch / Wear OS release before testing.

---

## 1. Goals

A workout tracker for HIIT sessions that:

1. Runs a configurable interval timer: **Prep → (Work → Rest) × Sets → Cool down**.
2. Plays a **bell sound through headphones** at each transition, with a countdown cue before each switch.
3. Has a **Wear OS companion** that shows the current phase, time remaining, **elapsed time, distance and heart rate**.
4. Saves every workout and shows **history with heart-rate charts overlaid on the HIIT intervals**.

---

## 2. Feature Scope

### 2.1 Phone app

| Area | Features |
|---|---|
| **Workout builder** | See **2.1.1** below. Simple builder (prepare, work, rest, cycles, sets, rest between sets, cool down) plus **Customize intervals** to edit each interval individually. Saved as named workouts. |
| **Live workout** | Large countdown, phase colour, **current interval name + description + image** (e.g. "Burpees"), "next up" preview, cycle X/N and set X/N, total elapsed/remaining, live HR, steps and distance from the watch. Pause, resume, skip forward/back, end. |
| **Audio cues** | Bell at each phase change; optional short beeps at 3-2-1 seconds; optional voice ("Work", "Rest"). Plays through headphones and lowers (ducks) music instead of stopping it. |
| **History** | List of past workouts (date, preset, duration, avg/max HR, distance, calories if available). |
| **Workout detail** | HR line chart with work/rest intervals drawn as colored bands behind it; per-interval stats (avg/max HR per work and rest block); HR zone breakdown. |
| **Settings** | Max HR / age for zones, sound choice and volume, countdown beeps on/off, vibration, units (km/mi). |

### 2.1.1 Workout builder (based on your reference screenshot)

**Top bar:** Close (✕) · Title "Add workout" / "Edit workout" · **Preview** (eye) · **Colour** (palette) · **Save** (✓).
**Summary line under the bar:** live total time and interval count, e.g. `04:00 • 16 intervals`, updating as values change.

**Simple builder fields** (each row: icon, label, − / value / + stepper; tap the value to type it directly; long-press ± to change quickly):

| Field | Meaning | Default | Unit / step |
|---|---|---|---|
| Title | Workout name | "Workout" | text |
| Prepare | Countdown before the first work interval | 10 | seconds, step 5 |
| Work | Work interval length. Optional **description** (e.g. "Squats") and **image** | 20 | seconds, step 5 |
| Rest | Rest interval length. Optional description and image | 10 | seconds, step 5 |
| Cycles | Work + rest pairs in one set | 8 | count, 1–99 |
| Sets | How many times the whole block of cycles repeats | 1 | count, 1–20 |
| Rest between sets | Longer rest between sets (ignored when Sets = 1) | 0 | seconds, step 5 |
| Cool down | Cool down after the last work interval | 0 | seconds, step 5 |

Values over 60 s display as `m:ss`. A field set to 0 is left out of the workout.

**Skip-rest rules (decided):**
- After the **last work interval of the workout**, go straight into cool down (or finish if cool down = 0).
- After the last work interval of a set, the normal rest is replaced by **Rest between sets** if it's above 0.
- Example: Prepare 10 + 20/10 × 8 cycles × 1 set = 1 prepare + 8 work + 7 rest = **16 intervals, 4:00** (prepare counts as an interval and is included in the total time).

### 2.1.2 Custom intervals screen (based on your second screenshot)

Tapping **Customize intervals** in the simple builder opens this screen. It expands the simple settings into the full numbered list (1 Prepare, 2 Work, 3 Rest, 4 Work … 16 Work, then Cool down if set), and from then on each interval is edited on its own. Good for circuits (Work = Burpees, Work = Squats…) and pyramids (20 s, 30 s, 40 s…).

**Top bar:** Close (✕) · "Add workout" / "Edit workout" · **Sets** (square icon showing the current number, e.g. ①) · **Title** (T, rename the workout) · **Preview** (eye) · **Colour** (palette) · **Save** (✓).

**Number of sets dialog** (tap the Sets icon):
- Title "Number of sets", − / value / + stepper, number keyboard opens with the value selected so you can type straight over it. **Cancel** / **OK**.
- Range 1–20. The icon in the top bar updates to show the new number.
- The custom list is **one set**; the app repeats it that many times.
- **Prepare** intervals at the start of the list run **once** (before set 1) and **Cool down** intervals at the end run **once** (after the last set). Everything in between repeats.
- Extra field in the dialog (my addition): **Rest between sets** (seconds, default 0), inserted between each repeat. The last rest before a rest-between-sets or the cool down is skipped, same as the simple builder.
- The summary line shows the full total including all sets, e.g. `07:50 • 31 intervals • Workout` for 2 sets of the 20/10 × 8 list with no rest between sets.
- Live workout and history show **set X of N**.
**Summary line:** `04:00 • 16 intervals • <workout title>`, updating live.

**Each interval row:**

| Part | What it does |
|---|---|
| **Number** (1, 2, 3…) | Position in the workout |
| **▲ / ▼ arrows** | Tap to move up/down one place; **tap and hold** to drag and reorder |
| **Type icon** (runner / dumbbell / figure / chair / sofa) | **Tap to change the interval type** (Prepare, Work, Rest, Rest between sets, Cool down). Changes the icon and live-workout colour |
| **⋮ menu** | Duplicate, add/change image, move to top / bottom, delete |
| **Name** | Defaults to the type ("Work", "Rest"); tap to rename (e.g. "Burpees") |
| **Add description** | Optional text shown on the phone during that interval |
| **− / value / +** | Duration in seconds (step 5, tap value to type; `m:ss` over 60 s) |
| **+ (top right of row)** | Insert a new interval **directly after** this one |
| **Swipe left/right** | Delete the interval (with an **Undo** snackbar) |

**Bottom of screen:**
- **Discard customizations** — goes back to the simple builder; asks for confirmation since all per-interval edits are lost.
- **Scroll to top** button (bottom left) for long lists.
- **Add (+) floating button** (bottom right) — adds a new interval at the end (defaults to a copy of the last Work interval).
- Hint text: "Tap interval icon to change it · Tap and hold arrows to reorder · Swipe to delete".

**Behaviour rules:**
- A customized workout shows a **Custom** badge in the workout list, and the builder opens straight into this screen when you edit it.
- Cycle and set numbers for history and the live screen are worked out from the list: each Work counts as a new cycle; each repeat from the Number of sets dialog (or a manual "Rest between sets" interval) starts a new set.
- Minimum: one Work interval. Save is disabled with an empty list.
- Long lists (50+ intervals) must scroll smoothly — use `LazyColumn` with stable keys per interval.

**Preview (eye):** shows the full interval list with times and colours, plus a timeline bar of the whole workout.

**Colour (palette):** pick an accent colour for this workout, used on its card in the workout list and history. Phase colours stay fixed (orange work, blue rest) so the live screen is always readable.

**Images:** pick from the gallery or camera; stored in app storage, resized to ~512 px. Shown on the phone during the interval. The watch shows the name only (images aren't sent to the watch in v1).

### 2.2 Watch app (Wear OS)

| Area | Features |
|---|---|
| **Start** | Start from **either device**: pick a preset on the watch (synced from phone) and the phone follows, or start on the phone and the watch launches and follows. |
| **Live screen** | Phase colour + countdown ring, interval name (e.g. "Burpees"), cycle X/N and set X/N, heart rate, steps, distance, elapsed time. |
| **Cues** | Haptic pulse at each transition (and 3-2-1). Sound is played by the phone (headphones are paired to the phone); the watch only vibrates. |
| **Distance** | Estimated from **steps** (no GPS), so it works for indoor workouts. Shown alongside step count. |
| **Controls** | Pause / resume / skip / end. Rotary input or swipe between pages (Timer page, Stats page). |
| **Ongoing activity** | Stays visible on the watch face / recents while a workout is running. |
| **Tile (later)** | Quick-start tile for the last used preset. |

### 2.3 Out of scope for v1

- Cloud accounts / sync across phones
- Social sharing, leaderboards
- iOS / Apple Watch
- Non-HIIT workout types (can be added later)

---

## 3. Architecture

### 3.1 Who is in charge during a workout?

**Recommendation:** the **watch records the sensors**, and **both devices run the same timer engine** from a shared start time.

- The **watch** owns the exercise session via Health Services (HR, steps, step-based distance, calories). It's the device with the sensors, and it keeps working if the phone drops out.
- The **phone** plays the bell sounds (your headphones are paired to the phone) and shows the big live screen. If the phone isn't connected, the watch still vibrates at every switch so the workout carries on.
- Both compute phase from the same `startTimestamp + preset + pause log`, so they stay in step without sending a message every second. Pause/resume/skip events are sent over the Wearable Data Layer.
- At the end, the watch sends the full sample set to the phone, which stores it in the database.

**Fallback:** the phone can run a workout **without a watch** (timer + bells only, no HR/distance).

### 3.2 Module layout

```
hiit-tracker/
├── app/            # Phone app (Jetpack Compose)
├── wear/           # Wear OS app (Compose for Wear OS)
├── core/
│   ├── model/      # Shared data classes: Preset, Phase, Workout, HrSample…
│   ├── timer/      # Pure-Kotlin interval engine (no Android deps, unit-tested)
│   └── sync/       # Data Layer message/path constants + serializers
├── data/           # Room database, repositories (phone)
└── build-logic/    # Gradle convention plugins (optional)
```

Both `app` and `wear` use the **same `applicationId`** — required for the Wearable Data Layer to pair them.

### 3.3 Tech stack

| Concern | Choice |
|---|---|
| Language | Kotlin |
| UI (phone) | Jetpack Compose + Material 3, custom dark theme (black, orange work, blue rest) |
| UI (watch) | Compose for Wear OS (Material 3 for Wear) |
| Architecture | MVVM, Kotlin Coroutines + Flow, Hilt for DI |
| Database | Room (phone); small Room or DataStore cache on watch |
| Watch sensors | **Health Services** `ExerciseClient` with GPS **off** (`isGpsEnabled = false`). Data types: `HEART_RATE_BPM`, `STEPS`, `DISTANCE` (estimated from steps), `CALORIES_TOTAL`. Exercise type `HIGH_INTENSITY_INTERVAL_TRAINING`. |
| Distance accuracy | Step-based distance uses the stride length Health Services estimates from the user's height/profile. Add an optional **stride-length calibration** in Settings to correct it (distance = steps × stride) if the estimate is off for HIIT moves. |
| Phone ↔ watch | **Wearable Data Layer**: `MessageClient` (live events), `DataClient` (presets), `ChannelClient` (end-of-workout sample upload) |
| Background running | Foreground service (phone, type `mediaPlayback` / `health`); Health Services + `OngoingActivity` on watch |
| Audio | `SoundPool` for low-latency bell/beeps, `AudioFocusRequest` with `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` so music ducks rather than stops |
| Charts | **Vico** (Compose-native) — HR line + interval bands as a custom background layer |
| Health Connect | Optional v2: write completed workouts to Health Connect |
| Testing | JUnit + Turbine (timer engine), Compose UI tests, Robolectric for Room |

> **Versions:** use the latest stable Android Studio, AGP, Kotlin, Compose BOM and Wear libraries at setup time. Set `targetSdk` to the current Google Play requirement. Watch `minSdk` should be Wear OS 4 (API 33) or later for current Health Services features.

---

## 4. Data Model (draft)

```kotlin
enum class PhaseType { PREPARE, WORK, REST, REST_BETWEEN_SETS, COOL_DOWN }

data class StepTemplate(           // Work or Rest row in the simple builder
    val durationSec: Int,
    val description: String? = null,
    val imageUri: String? = null
)

data class Preset(
    val id: Long,
    val title: String,
    val accentColor: Int,
    val prepareSec: Int,
    val work: StepTemplate,
    val rest: StepTemplate,
    val cycles: Int,
    val sets: Int,
    val restBetweenSetsSec: Int,
    val coolDownSec: Int,
    val customIntervals: List<IntervalStep>? = null,  // non-null = "Custom"; one set, overrides the simple fields
    val customSets: Int = 1,                          // times the custom list repeats (Number of sets dialog)
    val customRestBetweenSetsSec: Int = 0
)

data class IntervalStep(           // one row in "Customize intervals"
    val type: PhaseType,
    val name: String,              // "Work", "Burpees", "Rest"…
    val description: String? = null,
    val imageUri: String? = null,
    val durationSec: Int,
    val cycle: Int? = null,
    val set: Int? = null
)

// Single source of truth for what actually runs:
fun Preset.toIntervals(): List<IntervalStep> =
    if (customIntervals != null) expandCustom()  // repeats the middle of the list customSets times; prepare/cool down once
    else expandSimple()                          // applies the skip-rest rules in 2.1.1

data class PhaseSegment(           // one entry per interval actually performed
    val workoutId: Long,
    val index: Int,
    val type: PhaseType,
    val name: String,
    val cycle: Int?,
    val set: Int?,
    val startMs: Long,
    val endMs: Long,
    val skipped: Boolean = false
)

data class Workout(
    val id: Long,
    val presetSnapshot: Preset,   // copy, so later preset edits don't change history
    val startMs: Long,
    val endMs: Long,
    val distanceMeters: Double?,  // estimated from steps
    val steps: Int?,
    val avgHr: Int?,
    val maxHr: Int?,
    val calories: Double?,
    val completed: Boolean
)

data class HrSample(val workoutId: Long, val timestampMs: Long, val bpm: Int)
data class StepSample(val workoutId: Long, val timestampMs: Long, val cumulativeSteps: Int, val distanceMeters: Double)
```

The HR chart is built by plotting `HrSample` over time and drawing each `PhaseSegment` as a shaded band (WORK = warm color, REST = cool color). `StepSample` also gives steps per interval (e.g. how many steps in each work block).

---

## 5. Timer Engine (core/timer)

- Pure Kotlin, no Android imports → fully unit-testable.
- Input: the flat interval list from `Preset.toIntervals()`, `startMs`, list of pause/resume/skip events. The engine doesn't care whether the workout was simple or custom.
- Output: `TimerState(currentIndex, interval, nextInterval, remainingMs, elapsedMs, totalRemainingMs, isFinished)` for any given clock time.
- The same list is sent to the watch at start, so both devices run identical intervals.
- Emits `Cue` events (`Countdown(3|2|1)`, `PhaseChange(to)`, `Finished`) for audio/haptics.
- Uses the **monotonic clock** (`SystemClock.elapsedRealtime`) for timing, not wall-clock, so it isn't affected by time changes.
- Pre-schedules cues so the bell fires on the exact second rather than drifting.

---

## 6. Audio Details

- Sounds bundled in `res/raw`: `bell_start.ogg`, `bell_rest.ogg`, `beep_short.ogg`, `bell_finish.ogg` (royalty-free / self-made).
- Load all into `SoundPool` when the workout screen opens for instant playback.
- Usage attributes `USAGE_ASSISTANCE_SONIFICATION` (or `USAGE_GAME`) so it routes to Bluetooth headphones alongside music.
- Request transient-duck audio focus just before each cue, release right after.
- Playback runs inside the foreground service so it keeps working with the screen off.

---

## 7. Permissions

**Phone**
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (and/or `FOREGROUND_SERVICE_HEALTH`)
- `POST_NOTIFICATIONS`
- `WAKE_LOCK`

**Watch**
- `BODY_SENSORS` (or the newer granular health permission, e.g. `READ_HEART_RATE`, on newer Wear OS)
- `ACTIVITY_RECOGNITION` (steps and step-based distance)
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_HEALTH`
- No location permission needed, since GPS isn't used
- `VIBRATE`, `WAKE_LOCK`

A clear permissions onboarding screen on both devices explains why each is needed.

---

## 8. Screens

**Phone**
1. Home — presets list, "Start" button, last workout summary
2. Workout builder — simple builder (2.1.1) and custom intervals list (2.1.2), with preview
3. Live workout — countdown, phase color, set counter, HR/distance from watch
4. Workout summary — shown when finished, save/discard
5. History — list with filters
6. Workout detail — HR + intervals chart, per-interval table, zones
7. Settings

**Watch**
1. Preset picker
2. Live timer page (countdown ring, phase, set)
3. Live stats page (HR, steps, distance, elapsed)
4. Pause/end page
5. Summary

---

## 9. Milestones

| # | Milestone | Done when |
|---|---|---|
| 1 | **Project skeleton** | Multi-module Gradle project builds; phone + watch apps launch on emulators; shared `applicationId`. |
| 2 | **Timer engine** | `core/timer` complete with unit tests for all phase transitions, pause, skip. |
| 3 | **Phone timer + audio** | Run a preset on the phone with bells through headphones, screen off, music ducking. |
| 4 | **Workouts & storage** | Room DB; simple builder and custom intervals screen (add, insert, reorder, swipe-delete, change type); workouts saved with phase segments. |
| 5 | **Watch workout** | Health Services session on the Galaxy Watch with live HR, steps, step-based distance, elapsed; haptic cues; ongoing activity. |
| 6 | **Phone ↔ watch sync** | Presets sync to watch; start/pause/skip from either device; samples uploaded at end. |
| 7 | **History & charts** | History list + detail chart with HR over interval bands, per-interval stats. |
| 8 | **Polish** | Settings, HR zones, onboarding, icons, edge cases (watch disconnects mid-workout, app killed, phone call interrupts). |
| 9 | **v2 ideas** | Health Connect export (so Samsung Health sees workouts), watch tile, voice cues, complex workouts (different work/rest per set), optional "outdoor mode" with GPS distance and route map. |

---

## 10. Dev Environment Setup

1. Install latest stable **Android Studio** (includes SDK, emulators, Wear OS templates).
2. SDK Manager: install the latest Android platform plus a **Wear OS** system image.
3. Create emulators: one Pixel phone, one Wear OS (large round) watch. Pair them using **Device Manager → Pair Wearable**.
4. **Galaxy Watch testing** (strongly recommended for real HR and steps):
   - On the watch: *Settings → About watch → Software information* → tap **Software version** repeatedly until Developer options unlock.
   - *Settings → Developer options*: turn on **ADB debugging** and **Wireless debugging** (watch and computer on the same Wi-Fi).
   - On the computer: `adb pair <ip>:<pair-port>` with the code shown on the watch, then `adb connect <ip>:<port>`.
   - Install the phone app on your phone and the wear app on the watch from Android Studio; the Galaxy Wearable app keeps them paired.
   - Note: Samsung Health may also be recording if you start a workout there — only start the workout from this app to avoid duplicate sessions.
5. Health Services on the emulator supports **synthetic data** (fake HR, distance) for testing without a real watch.
6. Create the project: *New Project → Wear OS → Empty App* and tick "pair with phone app", or create a phone project and add a Wear OS module. Then add `core`, `data` modules.
7. Set up version control (Git) and a CI build (GitHub Actions) running unit tests on each push.

---

## 11. Open Questions for You

### Decided
- ✅ **Headphones:** paired to the phone → phone plays bells, watch vibrates.
- ✅ **Watch:** Samsung Galaxy Watch (Wear OS).
- ✅ **Distance:** estimated from steps, no GPS (works indoors).

- ✅ **Starting a workout:** from both phone and watch; the other device follows.
- ✅ **Watch model:** Galaxy Watch4 / Watch5.
- ✅ **Skip last rest:** yes, final work block goes straight into cool-down.
- ✅ **Health Connect:** v2, not v1.
- ✅ **App name:** Hiit Me Daddy.
- ✅ **Look:** dark theme with bright accents — black background, **orange = work**, **blue = rest**, plus a neutral colour for prep and a soft green for cool-down. Same colours on phone, watch and history charts.

- ✅ **Interval builder:** simple builder (section 2.1.1) + custom intervals screen (section 2.1.2), based on your two reference screenshots.

All questions answered — ready to start Milestone 1.
