# IronPulse — Android pose rep tracker

IronPulse counts **push-ups, pull-ups, dips, sit-ups and squats** from your phone camera, cheers at rep milestones, unlocks exercise-specific nicknames and ranks your best Max Challenge sets.

- **Package:** `com.ironpulse.app`
- **Version:** 1.0.0 (versionCode 1)
- **Minimum Android:** Android 8.0 (API 26)
- **Target Android:** Android 15 (API 35)
- **APK for testing:** `dist/IronPulse-1.0.0.apk` — about 49 MB, release build signed with a test/debug key, for ARM phones (`arm64-v8a` and `armeabi-v7a`)
- **SHA-256:** `1ae1245a6ca44d8aea3a31214a5e4fcaea61fca3d97139512435ae4125ff6887` (check it again after any rebuild)

---

## Design direction

- **Product:** a camera rep counter and training log for home athletes.
- **Character:** grounded, warm, exact.
- **World:** black, warm white and burnt orange. The app follows the phone's light or dark mode automatically. Light mode uses a warm white page with near-black ink; dark mode uses a true black page with warm white ink. The darker orange accent marks actions, today's chart bar and key figures.
- **Glass:** cards, rows, chips, fields and the bottom bar use frosted glass surfaces. They have soft top-to-bottom fills, a thin bright edge and a low ambient orange or fog glow behind them. The camera stage stays dark in both modes so the preview, badges and pose lines stay readable.
- **Moments:** the camera preview on Train and the daily rep count plus seven-day chart on Home carry the visual weight. Cards and controls stay quiet.
- **Signature:** a new flat `IP` monogram with a cast-iron tile, a white I and a burnt-orange P pulse. It is the launcher icon, the themed monochrome icon and the lockup on the first-run screen. Navigation icons are one line set with the same stroke.
- **Removed:** amber-to-teal gradients, the old ring-and-wave logo, competing cyan accent, condensed bold headings, tracked uppercase labels, all-caps buttons and message text, and noisy rank/tier backgrounds.

The design pass follows the open-source **unslop** method by Damir Sokolovsky ([heydamir/unslop](https://github.com/heydamir/unslop), CC BY 4.0). Its rules were adapted to Android layouts, drawables and Java; the plugin itself is not shipped in the APK.

---

## What is in the app

### 1. First-run profile
On first launch, enter **full name, age and email**. The form validates each field. The profile is stored on the phone only. You can edit it later from the Profile tab.

### 2. Trainer (camera rep counter)
- Choose Push-up, Pull-up, Dips, Sit-up or Squat.
- Choose **Quick set** or **Max challenge**.
- Use the **back camera** (default) or tap **Flip** for the **front camera**.
- CameraX preview + bundled Google ML Kit pose detection run fully on the device.
- A skeleton overlay shows the detected joints. It follows the real preview shape and mirrors only on the front camera, so the drawing stays on the body when you flip.
- The coach line tells you what to do next: lower, push up, sit up, stand up, etc.
- Reps count only after a clear top position, a clear bottom position and a return, with angle smoothing, frame holds, a 500 ms cooldown and a side-view orientation check. Noisy or wrong-exercise movement does not add reps.
- Leaving the trainer or locking the phone in the middle of a set saves the reps already counted.
- If the camera fails or stops sending frames during a set, the set stops and its counted reps are saved. The screen then shows a clear reason (busy, turned off, blocked, or stopped) with a **Try again** button. Late frames from the old camera are ignored.
- The counter uses the body side that has all needed joints visible. A hidden elbow or ankle on the other side does not block a valid rep.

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
| Push-up | 10 Floor Rookie | 25 Iron Apprentice | 50 Steel Pusher | 100 Floor Crusher | 250 Gorilla Press | 500 Titan of the Floor | 1000 Atlas Unchained | 2500 Legend of the Iron Floor |
| Pull-up | 5 Bar Gripper | 15 Sky Climber | 30 Bar Bandit | 60 Eagle Pull | 120 Gravity Defier | 250 Valkyrie of the Bar | 500 Sky Sovereign | 1000 Legend of the Heights |
| Dips | 10 Dip Initiate | 25 Parallel Pro | 50 Triceps Smith | 100 Bench Breaker | 200 Iron Arch | 400 Titan's Arms | 800 Sovereign of Steel | 1600 Legend of the Dip |
| Sit-up | 15 Core Cadet | 30 Crunch Captain | 60 Abdominal Storm | 100 Core Crusher | 200 Six-Pack Sage | 400 Core Colossus | 800 Anvil Abs | 1600 Legend of the Core |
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

### Quick phone test checklist

- [ ] Install and open IronPulse. Enter full name, age and email. You land on Home with your name.
- [ ] Open Train and allow Camera. The back-camera preview appears and the skeleton lines up with your body.
- [ ] Tap Flip. The front-camera preview is mirrored and the skeleton is still on your body. Move left and right to check it tracks you.
- [ ] Start a Push-up set. Do 2 clean side-view reps. The count goes up by 2 and a tick plays on each rep.
- [ ] Do a half rep or shake the phone. The count does not change. The coach line tells you the next move.
- [ ] Reach 5 reps. A banner and confetti show at the top, the cheer plays, the phone vibrates, and the voice says the number and the cheer.
- [ ] Try Pull-up, Dips, Sit-up and Squat. Each counts clean reps and rejects standing arm curls or wrong movement.
- [ ] Start a set, count 2 reps, then press Home and reopen the app. The set shows in Home's recent sets.
- [ ] During a set, open Quick Settings and turn off Camera access (Android 12 or newer), then return. The app shows a camera error, keeps the reps you already counted, and **Try again** works after you turn access back on. If your phone cannot do this, open another camera app during a set and return: the set should be saved, not lost.
- [ ] Finish a Max Challenge set. The summary appears. **View ranks** opens Ranks and your best score is in order.
- [ ] Open Profile and switch voice, sound and vibration off and on. Each change works.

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

`gradle testDebugUnitTest` — **56 tests, 0 failures, 0 errors, 0 skipped**:

| Suite | Tests | What it covers |
|---|---:|---|
| `ProgressRulesTest` | 8 | Milestone numbers, next milestone, cheers, all five nickname ladders, unlock boundaries |
| `ProfileValidatorTest` | 4 | Name/age/email rules, boundaries, international names |
| `RepCounterTest` | 14 | Angle math, full rep cycles for all five exercises, no double counting, jitter rejection, low-visibility rejection, visible-side choice, side-view rejection, wrong-exercise rejection, reset |
| `StatsCalculatorTest` | 6 | Seven-day totals, streaks, lifetime per exercise, recent sets, daily goal cap, time zones |
| `LeaderboardTest` | 5 | Sorting, insertion, ties, ranks, titles, every exercise board |
| `AppRepositoryTest` | 8 | Persistence, Max Challenge best logic, zero sessions, title unlocks, settings, reset, corrupt data |
| `OnboardingActivityTest` | 4 | First-run save, invalid fields, auto-redirect for existing profile, edit mode |
| `MainActivityTest` | 7 | No-profile redirect, dashboard, ranks + chip switching + Max Challenge jump, titles tab, profile + toggles + edit, trainer without camera permission, camera loss during a set saves reps and stops the set |

Also checked:
- WAV headers for `tick.wav`, `cheer.wav`, `finish.wav` (PCM 16-bit mono, 44.1 kHz, valid durations).
- Release APK signature and manifest via `apksigner` and `aapt`.
- APK contents include the bundled ML Kit pose model assets.

### What is NOT hardware-tested

There is no physical Android phone or working camera/accelerated emulator in this workspace. So these parts were compiled, reviewed and covered by unit/UI tests where possible, but **were not run on a real camera**:

- Live CameraX preview on rear and front cameras.
- Real ML Kit pose inference and skeleton alignment on actual camera frames.
- Real mid-set camera errors (another app taking the camera, camera access turned off, or frames stopping). The save-and-stop path is unit-tested with a simulated loss, but no real camera produced the error here.
- Real speaker output of the sound effects and the phone's text-to-speech voice.
- Exact look of the light/dark glass design, the frosted cards and the new `IP` launcher icon on a real phone. The browser render was blocked here, so this design pass was checked by resource review, build and UI tests, not by screenshot. Check both phone modes and the home-screen icon on your device.
- Exact look of the camera screen on different screen sizes.

Test those first on your phone. If the counter is off for your camera angle, use the side-view tips and keep your whole body in frame. Rep counting is a training aid, not an official judge or a medical device.
