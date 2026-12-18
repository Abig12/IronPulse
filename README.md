# IronPulse — Android pose rep tracker

IronPulse counts **push-ups, pull-ups, dips, sit-ups and squats** from your phone camera, cheers at rep milestones, unlocks exercise-specific nicknames and ranks your best Max Challenge sets.

- **Package:** `com.ironpulse.app`
- **Version:** 1.0.0 (versionCode 1)
- **Minimum Android:** Android 8.0 (API 26)
- **Target Android:** Android 15 (API 35)
- **APK for testing:** `dist/IronPulse-1.0.0.apk` — about 49 MB, release build signed with a test/debug key, for ARM phones (`arm64-v8a` and `armeabi-v7a`)
- **SHA-256:** `b71f9a5b1c347780194548c15e8af59273a5d42a4cdfec422f38e8ad79f27a4f` (check it again after any rebuild)

---

## What is in the app

### 1. First-run profile
On first launch, enter **full name, age and email**. The form validates each field. The profile is stored on the phone only. You can edit it later from the Profile tab.

### 2. Trainer (camera rep counter)
- Choose Push-Up, Pull-Up, Dips, Sit-Up or Squat.
- Choose **Quick set** or **Max challenge**.
- Use the **back camera** (default) or tap **Flip** for the **front camera**.
- CameraX preview + bundled Google ML Kit pose detection run fully on the device.
- A skeleton overlay shows the detected joints.
- The coach line tells you what to do next: lower, push up, sit up, stand up, etc.
- Reps count only after a clear top position, a clear bottom position and a return, with angle smoothing, frame holds, a 500 ms cooldown and a side-view orientation check. Noisy or wrong-exercise movement does not add reps.
- Leaving the trainer or locking the phone in the middle of a set saves the reps already counted.

**Camera tips:** all exercises need a **side view**. Put the phone on the floor or a low stand for push-ups. Keep the whole body, bar or bench in frame. The trainer shows an exercise-specific tip above the buttons.

### 3. Milestones, sound effects and voice
Milestones per set are:

`5, 10, 15, 20, 25, 30, 40, 50, 60, 75, 100, 125, 150, 175, 200`, then every `50` (`250, 300, 350, ...`).

Why these numbers: early milestones are close together so new athletes get quick feedback; after 200, every 50 keeps the cheers useful without being noisy.

At each milestone the app:
- shows a pop-up banner on top of the camera (`10 REPS` + a motivational line),
- fires confetti,
- plays an original synthesized cheer,
- gives a short vibration (can be turned off),
- speaks the number and the cheer with the phone's English text-to-speech voice, for example: **"Ten push ups! You crushed it!"**

Every counted rep also plays a short synthesized tick. Finishing a set plays a separate fanfare.

**Audio is original.** All tones, chords and effects are synthesized by `tools/generate_sfx.py`. No League of Legends, Mobile Legends or other game assets are included.

### 4. Nickname ladders (Titles tab)
Nicknames unlock from **lifetime reps for that exercise**. Each exercise has its own ladder. The default title is **Rookie**.

| Exercise | 1st | 2nd | 3rd | 4th | 5th | 6th | 7th | 8th |
|---|---|---|---|---|---|---|---|---|
| Push-Up | 10 Floor Rookie | 25 Iron Apprentice | 50 Steel Pusher | 100 Floor Crusher | 250 Gorilla Press | 500 Titan of the Floor | 1000 Atlas Unchained | 2500 Legend of the Iron Floor |
| Pull-Up | 5 Bar Gripper | 15 Sky Climber | 30 Bar Bandit | 60 Eagle Pull | 120 Gravity Defier | 250 Valkyrie of the Bar | 500 Sky Sovereign | 1000 Legend of the Heights |
| Dips | 10 Dip Initiate | 25 Parallel Pro | 50 Triceps Smith | 100 Bench Breaker | 200 Iron Arch | 400 Titan's Arms | 800 Sovereign of Steel | 1600 Legend of the Dip |
| Sit-Up | 15 Core Cadet | 30 Crunch Captain | 60 Abdominal Storm | 100 Core Crusher | 200 Six-Pack Sage | 400 Core Colossus | 800 Anvil Abs | 1600 Legend of the Core |
| Squat | 15 Squat Scout | 30 Quad Squire | 60 Thunder Thighs | 100 Iron Foundation | 200 Knee Driver | 400 Squat Titan | 800 Colossus of Legs | 1600 Legend of the Squat |

When a set crosses a tier, a **NEW TITLE UNLOCKED** banner appears during the set, the voice announces it, and the set summary lists every new title. The Titles tab shows the current title, progress to the next tier and the full ladder with unlocked / next / locked states.

### 5. Ranks (max-rep competition)
- Each exercise has its own board.
- Finish a **Max Challenge** set to enter your best single-set score.
- A higher Max Challenge set replaces your personal best. Quick sets and lower sets never replace it.
- The list is sorted by reps (highest first). Ties put you first.
- Top three places get gold, silver and bronze rank badges.

**Important — this version is a device leaderboard, not a global online leaderboard.** The other names are built-in benchmark rivals. Your best score is stored on this phone and compared with those benchmark scores. There is no account system, no server and no cloud sync. The app labels this clearly on the Ranks tab. A real multi-player board is the next step and needs a hosted backend.

### 6. Dashboard
- Greeting with your first name and today's date.
- Today's reps against a 50-rep daily goal, with progress bar and a changing motivational line.
- Current day streak, this week's reps and lifetime reps.
- Seven-day bar chart with today highlighted.
- Current title and lifetime reps for each of the five exercises.
- The last six sets with mode, reps, time and date.

### 7. Profile
- Name, age, email, initials avatar and member-since date.
- Lifetime totals: reps, sets, active days, best day and longest streak.
- Toggles for voice coach, sound effects and haptic buzz.
- Edit profile.
- Reset progress (removes sets, bests and titles, keeps profile and settings).
- Data/privacy notes and the audio/counter disclaimer.

---

## Install on an Android phone

1. Copy `dist/IronPulse-1.0.0.apk` to the phone.
2. Open it and allow **Install unknown apps** for the file manager or browser when Android asks.
3. Open IronPulse and allow **Camera** when asked.

With USB debugging and `adb`:

```bash
adb install -r dist/IronPulse-1.0.0.apk
```

The APK is signed with a test/debug key. It is fine for side-loading and testing; replace it with a private release key before publishing to a store. It contains native ARM libraries only, so it is for real phones, not x86 emulators.

### Permissions in the APK

- `CAMERA` — pose counting.
- `VIBRATE` — celebration buzz.
- Declared by the bundled ML Kit / WorkManager libraries, not used by IronPulse code: `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`.

The app has no server and makes no HTTP calls. Pose inference uses the model files bundled inside the APK. Profile, history, bests and settings stay in private app storage on the phone.

---

## Build from source

Requirements: JDK 17, Android SDK platform 35 and build-tools 35.0.0.

```bash
# local.properties must contain: sdk.dir=/path/to/android-sdk
./gradlew assembleRelease        # or use Gradle 8.9 directly
./gradlew testDebugUnitTest
```

This project was built with Gradle 8.9 and Android Gradle Plugin 8.7.3.

Key dependencies:
- CameraX 1.4.1
- ML Kit pose detection 18.0.0-beta5 (bundled model, no Play Services download)
- Material Components 1.12.0
- AppCompat 1.7.0

---

## Automated checks

`gradle testDebugUnitTest` — **54 tests, 0 failures, 0 errors, 0 skipped**:

| Suite | Tests | What it covers |
|---|---:|---|
| `ProgressRulesTest` | 8 | Milestone numbers, next milestone, cheers, all five nickname ladders, unlock boundaries |
| `ProfileValidatorTest` | 4 | Name/age/email rules, boundaries, international names |
| `RepCounterTest` | 13 | Angle math, full rep cycles for all five exercises, no double counting, jitter rejection, low-visibility rejection, side-view rejection, wrong-exercise rejection, reset |
| `StatsCalculatorTest` | 6 | Seven-day totals, streaks, lifetime per exercise, recent sets, daily goal cap, time zones |
| `LeaderboardTest` | 5 | Sorting, insertion, ties, ranks, titles, every exercise board |
| `AppRepositoryTest` | 8 | Persistence, Max Challenge best logic, zero sessions, title unlocks, settings, reset, corrupt data |
| `OnboardingActivityTest` | 4 | First-run save, invalid fields, auto-redirect for existing profile, edit mode |
| `MainActivityTest` | 6 | No-profile redirect, dashboard, ranks + chip switching + Max Challenge jump, titles tab, profile + toggles + edit, trainer without camera permission |

Also checked:
- WAV headers for `tick.wav`, `cheer.wav`, `finish.wav` (PCM 16-bit mono, 44.1 kHz, valid durations).
- Release APK signature and manifest via `apksigner` and `aapt`.
- APK contents include the bundled ML Kit pose model assets.

### What is NOT hardware-tested

There is no physical Android phone or working camera/accelerated emulator in this workspace. So these parts were compiled, reviewed and covered by unit/UI tests where possible, but **were not run on a real camera**:

- Live CameraX preview on rear and front cameras.
- Real ML Kit pose inference and skeleton alignment on actual camera frames.
- Real speaker output of the sound effects and the phone's text-to-speech voice.
- Exact look of the camera screen on different screen sizes.

Test those first on your phone. If the counter is off for your camera angle, use the side-view tips and keep your whole body in frame. Rep counting is a training aid, not an official judge or a medical device.
