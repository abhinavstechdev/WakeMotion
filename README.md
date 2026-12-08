<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="96" alt="WakeMotion official logo" />
  <h1>WakeMotion</h1>
  <p><strong>The alarm that gets you moving.</strong></p>
  <p>An offline-first, sensor-verified Android smart alarm application built with Kotlin and Jetpack Compose.</p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--36)-111111?style=flat-square" alt="Platform Android 7.0+" />
    <img src="https://img.shields.io/badge/Language-Kotlin-111111?style=flat-square" alt="Language Kotlin" />
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-111111?style=flat-square" alt="UI Jetpack Compose Material 3" />
    <img src="https://img.shields.io/badge/Storage-100%25%20Local%20Offline-FF3B30?style=flat-square" alt="Offline Only Storage" />
  </p>
</div>

---

Traditional alarms fail at the hardest moment of the morning: when you are half-asleep, muscle memory taps **Snooze** or **Dismiss** before your brain is awake enough to make a conscious decision.

**WakeMotion** replaces passive button taps with verified physical movement or cognitive engagement. Using multi-sensor fusion and movement-cycle validation across Android's hardware motion sensors, WakeMotion ensures you actually sit up, stand, squat, walk, run, jump, or climb stairs before an alarm completes—while keeping an immediate, no-barrier genuine emergency stop available if real safety situations arise.

---

## Table of Contents

- [1. Project Overview](#1-project-overview)
- [2. Application Screenshots](#2-application-screenshots)
- [3. Feature Overview](#3-feature-overview)
- [4. How WakeMotion Works](#4-how-wakemotion-works)
- [5. Permissions & Hardware Sensors](#5-permissions--hardware-sensors)
- [6. Privacy & Data Storage](#6-privacy--data-storage)
- [7. Technical Documentation](#7-technical-documentation)
- [8. Installation & Setup](#8-installation--setup)
- [9. Troubleshooting](#9-troubleshooting)
- [10. Known Limitations](#10-known-limitations)
- [11. License & Usage](#11-license--usage)

---

## 1. Project Overview

WakeMotion is designed around a **Nothing OS + Swiss Minimalism** visual language—monochrome high-contrast cards, pure `#0D0D0D` AMOLED ringing surfaces, `#FF3B30` signal accents, dot-matrix display headings, and physics-tuned micro-interactions.

| Traditional Alarm | WakeMotion |
|---|---|
| Dismissed with a single sleepy tap or swipe | Requires full physical movement cycles or cognitive tasks |
| Easily tricked by shaking a phone on a nightstand | Multi-sensor anti-cheat validates orientation, cadence, gravity projection, and cycle phases |
| Silent failures when OEMs or permissions block playback | Built-in 8-point Permission Center, Alarm Health Diagnostics, and live Test Alarm |
| Unverified follow-up wakefulness | Optional Wake-Up Verification prompt (*"Are you still awake?"*) triggers a follow-up alarm if missed |
| All-or-nothing dismissal flows | Distinct paths for ordinary bypass protection (15s hold + math), accessible cognitive switch, and immediate genuine emergency stop |

---

## 2. Application Screenshots

> **Screenshot Availability Note:** Live screenshots could not be captured automatically inside the cloud build environment because no Android Emulator or ADB runtime is present in the server container. Rather than substituting generated mockups or unverified captures, real screenshots are left to be captured on a local emulator or physical Android device following [the Screenshot Capture Guide](docs/screenshots/CAPTURE_GUIDE.md).

Once captured into `docs/screenshots/`, every major screen and flow maps to the following gallery layout:

| Category | Expected Capture File | Source Screen / Activity |
|---|---|---|
| Onboarding | `docs/screenshots/01-onboarding.png` | `WakeMotionRoute.Onboarding` |
| Permission Management | `docs/screenshots/02-permissions.png` | `WakeMotionRoute.PermissionSetup` |
| Home Dashboard (Light & Dark) | `docs/screenshots/03-dashboard-light.png`, `04-dashboard-dark.png` | `WakeMotionRoute.Dashboard` |
| Alarm List & Editor | `docs/screenshots/05-alarms-list.png`, `06-alarm-editor.png` | `WakeMotionRoute.AlarmsList`, `AlarmEditor` |
| Challenge Selection | `docs/screenshots/07-challenge-selection.png` | `WakeMotionRoute.Challenges` |
| Active Alarm (AMOLED Lock Screen) | `docs/screenshots/08-ringing-amoled.png` | `AlarmRingingActivity` |
| Physical Challenges (Squat / Jump / Run / Shake) | `docs/screenshots/09-challenge-squat.png` – `12-challenge-shake.png` | `AlarmRingingActivity` + `SensorFusionEngine` |
| Cognitive Challenges | `docs/screenshots/13-cognitive-challenge.png` | `AlarmRingingActivity` |
| Challenge Completion | `docs/screenshots/14-challenge-complete.png` | `AlarmRingingActivity` |
| Emergency Dismissal & Bypass Guard | `docs/screenshots/15-emergency-dismiss.png` | `AlarmRingingActivity` |
| Wake-Up Verification | `docs/screenshots/16-wakeup-verification.png` | `WakeMotionRoute.WakeUpVerification` |
| Notes & Reminders | `docs/screenshots/17-notes-reminders.png` | `WakeMotionRoute.NotesList` |
| History & Statistics | `docs/screenshots/18-history-stats.png` | `WakeMotionRoute.ProgressStats`, `AlarmHistory` |
| Settings & Motion Controls | `docs/screenshots/19-settings.png` | `WakeMotionRoute.Settings` |

---

## 3. Feature Overview

### Smart Alarm & Reminder Management
- **7 Reminder & Alarm Modes:** Alarm Reminder, Standalone Alarm, Standard Reminder, Silent Reminder, Persistent Reminder, Checklist Reminder, and Countdown Timer alarms.
- **Interactive Time Wheel & Scheduling:** Vertically scrolling hour/minute/AM-PM wheel picker (`WheelTimePicker`), 12 recurrence modes (`Once`, `Daily`, `Weekdays`, `Weekends`, custom `Selected Days`, `Every Week`, `Every 2 Weeks`, `Monthly`, `Yearly`, and custom N-minute / N-hour / N-day intervals).
- **30 Built-In Ringtones + Custom Audio:** Local offline `.wav` catalog across 5 categories (*Minimalist*, *Gentle*, *Classic*, *Loud and Urgent*, *Ambient*), plus system sound selection, custom storage audio import with playback trimming, and randomized built-in selection.
- **Audio, Call & Hardware Safety:** Gradual fade-in volume, `AudioFocus` listener and phone-call audio/vibration ducking during active calls, 12 vibration patterns (including custom pulse/pause timing), optional slow `< 1 Hz` rear camera flash alert with photosensitive confirmation dialog, and configurable hardware volume button behavior (`Ignore`, `Snooze`, `Temporary 30s Silence`).
- **Companion Notes, Checklists & 10 Home Screen Widgets:** Pin, search, archive, lock private notes behind a 4-digit PIN, redact private note text on the lock screen, attach notes/checklists to alarms, and use 10 Jetpack AppWidgets (Next Alarm, Countdown, Streak, Weekly Activity, Quick Alarm, Alarm Status, Today Reminders, Upcoming Reminders, Quick Timer, and Checklist).

### Physical Activity Challenges
Eight challenge modes (`6` individual + `Random` + `Combined` multi-step sequences) across `Easy`, `Medium`, `Hard`, `Extreme`, and `Custom` difficulty presets:

| Challenge | Metric | Easy | Medium | Hard | Extreme | Verification Mechanism |
|---|---|---|---|---|---|---|
| **Squat** | Reps | 5 | 10 | 15 | 20 | 5-phase full-cycle state machine (standing -> descent -> bottom turnaround -> ascent -> standing stabilize) + posture drift check |
| **Jump** | Reps | 5 | 10 | 15 | 25 | 4-phase takeoff -> low-G airborne -> landing impact state machine + vertical dominance check |
| **Run** | Seconds | 10 | 20 | 30 | 60 | Sustained running stride cadence (132–275 spm) + vertical energy ratio (`>= 0.72`); rejects walking or wrist shaking |
| **Walk** | Steps | 20 | 50 | 100 | 200 | Hardware `TYPE_STEP_DETECTOR` gait tracking with cadence-gated vertical gait fallback when absent |
| **Stairs** | Steps | 15 | 25 | 40 | 60 | Step cadence + `TYPE_PRESSURE` barometer elevation checks to flag passive elevator rides |
| **Shake** | Cycles | 15 | 30 | 60 | 100 | Alternating axis-reversal detection with configurable intensity threshold |
| **Random** | Mixed | — | — | — | — | Picks randomly from user-approved challenges configured in Settings |
| **Combined** | Sequential | — | — | — | — | Chains multiple sequential physical steps in order before completion |

- **Guided Calibration & Sensor Diagnostics:** Interactive per-activity calibration profiles stored per challenge type, live telemetry graphing, multi-axis accelerometer/gyroscope/barometer readouts, and an anti-cheat rejection inspector.

### Cognitive & Standard Dismissal Options
- **Cognitive Dismissals:** Arithmetic problems (`Math Question`), phrase typing (`Type Phrase`), and dot-sequence recall (`Memory Pattern`).
- **Standard Dismissals:** `Tap`, `Swipe`, and `Hold 3 Seconds` for gentler reminders or non-physical alarms.

### Redesigned Emergency Dismissal & Anti-Bypass Protection
WakeMotion separates deliberate challenge avoidance from genuine user emergencies so alarms stay accountable without ever trapping a user:
- **Temporary 30-Second Silence:** Mutes ringing and pauses vibration for 30 seconds to gather composure or read instructions without completing or cancelling the alarm.
- **Accessible Cognitive Switch:** Injured, physically unable to exercise, or facing sensor issues? Switch a physical challenge to a cognitive challenge (`Math`, `Type Phrase`, or `Memory Pattern`) while logging the switch reason (`CHALLENGE_SWITCHED`).
- **Guarded Ordinary Bypass:** Dismissing an active challenge early without a physical/cognitive completion requires a continuous **15-second hold** (progress resets immediately on early release), followed by a 3-term arithmetic verification and an optional 3-minute Wake-Up Verification alarm (`ORDINARY_BYPASSED`).
- **Genuine Immediate Emergency Stop:** Available immediately inside the Emergency sheet—requires **no physical movement, no cognitive puzzle, no waiting timer, and no pass limit**. Immediately stops ringing, clears snoozes, cancels pending wake-up verification, disables one-shot alarms so they never auto-restart, and logs `EMERGENCY_DISMISSED` separately (never counted toward completed challenge streaks).
- **Active-Alarm Lock & Notification Guard:** Strict Mode and challenge settings cannot be weakened in Settings or the Alarm Editor while an alarm is ringing, and ringing notifications do not expose a shortcut Dismiss action when a challenge or Strict Mode is active.

### Statistics & Accountability
- **Weekly / Monthly / All-Time Analytics:** Current and longest streak, average dismiss duration, weekly wake-up success rate, bypass frequency percentage, and an animated daily consistency bar chart.
- **Behavioral Insights Engine:** Highlights dominant bypass hours, excessive snoozing, and high-reliability periods from real local history.
- **Separated Outcome Ledger (`AlarmHistoryScreen`):** Tracks all 8 outcomes independently (`Completed`, `Dismissed`, `Challenge Switched`, `Ordinary Bypassed`, `Snoozed`, `Missed`, `Emergency Dismissed`, `Failed`) alongside delivery latency (`+Ns`) and configurable auto-retention (`7`–`365` days).

### Design, Motion & Accessibility
- **Themes:** System, Light, and Dark palettes plus pure `#0D0D0D` AMOLED ringing mode.
- **Unified Motion System:** `LocalMotionSpec` controls screen transitions, shared elements, staggered lists, gesture physics, ambient motion, speed presets (*Snappy*, *Balanced*, *Calm*), intensity sliders (`40%–120%`), system animator-scale synchronization, and a *Live Motion Preview* control.
- **Accessibility:** Reduced-motion mode, low-impact challenge preferences, adjustable haptic intensity, photosensitive flash warning, and `>= 48.dp` interactive targets.

---

## 4. How WakeMotion Works

### Alarm Lifecycle
1. **Schedule:** `AlarmScheduler` schedules alarms via `AlarmManager.setAlarmClock` (with `setExactAndAllowWhileIdle` / `setAndAllowWhileIdle` fallbacks on permission denial) and persists across reboots via `BootAndTimeReceiver`.
2. **Trigger:** `AlarmReceiver` launches `AlarmForegroundService` (`mediaPlayback` foreground type) to acquire a wake lock, start `AlarmAudioEngine`, and post a full-screen intent notification (`AlarmRingingActivity`).
3. **Ring & Safeguards:** `AlarmRingingActivity` wakes the screen over the lock screen, renders the AMOLED interface (redacting private notes if enabled), monitors incoming calls for audio/vibration ducking, and enforces active-alarm edit locks.
4. **Verify Activity:** `SensorFusionEngine` registers available hardware sensors, runs moving-window feature extraction and `MotionClassifier` state machines, and streams live progress, confidence, and anti-cheat feedback.
5. **Handle Alternatives / Timeout:** The user can snooze (within configured max count), trigger a 30s temporary silence, switch to a cognitive task, perform a 15s hold + math ordinary bypass, use immediate Emergency Stop, or allow max ringing duration to time out (logged as `MISSED`).
6. **Follow-Up Wake Check:** If Wake-Up Verification is enabled (either on the alarm or chosen after an ordinary bypass), a timed confirmation screen asks *"Are you still awake?"*; timing out re-triggers a follow-up alarm.
7. **Log & Reschedule:** Every terminal outcome writes to `AlarmHistoryEntity`, updates app widgets, and calculates/schedules the next recurring occurrence.

### Alarm & Dismissal Flow

```mermaid
flowchart TD
    A[Alarm Scheduled via AlarmScheduler] --> B[AlarmReceiver -> AlarmForegroundService]
    B --> C[AlarmRingingActivity Over Lock Screen]
    C --> D{Ringing Path}

    D -->|Complete Physical / Cognitive Task| E[Challenge Verified]
    D -->|Max Ringing Timeout| F[Log MISSED & Post Missed Notification]
    D -->|Snooze Available| G[Reschedule Snooze + Log SNOOZED]

    D -->|Unable to Exercise / Sensor Issue| H[Switch to Cognitive Alternative]
    H -->|Solved| I[Log CHALLENGE_SWITCHED]

    D -->|Temporary Pause| J[30s Silence Timer Without Dismissal]
    J --> D

    D -->|Ordinary Bypass| K[15s Continuous Hold -> Release Resets]
    K --> L[3-Term Math Check]
    L --> M[Log ORDINARY_BYPASSED]

    D -->|Genuine Emergency| N[Immediate Emergency Stop - Zero Delay]
    N --> O[Stop Service, Clear Snooze/Verify, Log EMERGENCY_DISMISSED]

    E --> P{Wake-Up Verification Enabled?}
    I --> P
    M -->|Optional 3-Min Check| P

    P -->|No| Q[Reschedule Next Recurrence & Update Stats]
    P -->|Yes| R[Timed Prompt: Are You Still Awake?]
    R -->|Confirmed| Q
    R -->|Timed Out| B
```

---

## 5. Permissions & Hardware Sensors

### Android Permissions

| Permission | Why Required | Status | Fallback Behavior if Denied / Unavailable |
|---|---|---|---|
| `SCHEDULE_EXACT_ALARM` | Fires alarms at the exact second during Android Doze | **Required** (Android 12+) | Falls back to `setAndAllowWhileIdle`; alarms may be delayed by OS batching |
| `POST_NOTIFICATIONS` | Shows active alarm foreground notifications, reminders, and missed alerts | **Required** (Android 13+) | Notification UI cannot display reliably; tracked in Permission Center |
| `USE_FULL_SCREEN_INTENT` | Opens `AlarmRingingActivity` directly over the lock screen | **Required** (Android 14+) | Falls back to high-priority notification banner |
| `ACTIVITY_RECOGNITION` | Accesses hardware `TYPE_STEP_DETECTOR` and `TYPE_STEP_COUNTER` | **Required** (Android 10+) | Walk and Stairs fall back to vertical accelerometer gait estimation |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Prevents Doze / aggressive OEM throttling of alarm delivery | **Required** (Recommended) | Warnings surfaced in Permission Center & Alarm Health Diagnostics |
| `ACCESS_NOTIFICATION_POLICY` | Allows alarms flagged *Bypass DND* to ring through Do Not Disturb | **Optional** (Required only if *Bypass DND* is enabled) | Alarms respect active system DND / silent rules |
| `WAKE_LOCK` | Keeps CPU awake during alarm triggering and playback | **Install-time** | N/A |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keeps alarm audio and challenge tracking alive in the foreground | **Install-time** | N/A |
| `VIBRATE` | Plays tactile alarm vibration patterns and haptic UI feedback | **Install-time** | Audio / flash alert only if vibration hardware is missing |
| `RECEIVE_BOOT_COMPLETED` | Re-registers scheduled alarms after device reboot or app update | **Install-time** | N/A |

### Motion & Environmental Sensors

`SensorCapabilityManager` inspects 9 Android `SensorManager` sensors at runtime (`SensorFusionEngine` registers only the ones available on the device):

| Sensor Constant | Purpose in WakeMotion | Required? | Missing-Sensor Behavior |
|---|---|---|---|
| `TYPE_ACCELEROMETER` | Primary raw acceleration magnitude, fall/airborne detection | **Core** | Physical challenges warn user; Cognitive Switch / Emergency Stop remain available |
| `TYPE_GRAVITY` | Extracts true vertical vs. horizontal planes regardless of phone angle | Recommended | Estimated via low-pass exponential filter on raw accelerometer |
| `TYPE_LINEAR_ACCELERATION` | Separates body movement from gravity | Recommended | Derived by subtracting estimated gravity vector from raw accelerometer |
| `TYPE_GYROSCOPE` | Detects wrist rotation and rapid phone-shaking cheats | Recommended | Falls back to acceleration-jerk and multi-axis reversal heuristics |
| `TYPE_ROTATION_VECTOR` | Tracks pitch/tilt posture stability during squats | Optional | Tilt estimated from gravity vector dot product |
| `TYPE_STEP_DETECTOR` / `TYPE_STEP_COUNTER` | Hardware step pulses for Walk, Run, and Stairs | Optional | Uses cadence-validated vertical accelerometer peaks (`132–275` spm for Run, cadence-gated steps for Walk/Stairs) |
| `TYPE_PRESSURE` | Barometric altitude change check for Stairs & elevator rejection | Optional | Relies on step detector + vertical energy checks without altitude verification |
| `TYPE_PROXIMITY` | Auxiliary pocket/chest placement context | Optional | Pocket/chest posture relies on gravity/orientation stability |

### Android Background Execution & OEM Battery Restrictions
Modern Android OEMs (Xiaomi/Redmi/Poco, Oppo/Realme, Vivo, Huawei/Honor, OnePlus, Samsung) frequently pause background execution overnight even when `SCHEDULE_EXACT_ALARM` is granted. WakeMotion's `PermissionStatusManager` explicitly detects these manufacturers and guides users inside **Permission Center** and **Alarm Diagnostics** to:
1. Set Battery usage to **Unrestricted**.
2. Enable **Auto-Start** (MIUI / ColorOS / FuntouchOS / OxygenOS).
3. Avoid swiping or force-stopping WakeMotion if OEM rules terminate scheduled jobs.

---

## 6. Privacy & Data Storage

WakeMotion operates **100% locally on-device**:
- **Zero Network Calls & No Accounts:** `AndroidManifest.xml` does not declare `INTERNET`. There are no user accounts, login walls, cloud databases, analytics SDKs, crash telemetry, or ad networks.
- **On-Device Persistence:**
  - Structured alarms, notes/checklists, custom ringtone metadata, and alarm history live in a local Room SQLite database (`wakemotion_db`).
  - User settings, calibration profiles, animation preferences, diagnostics timestamps, and optional 4-digit PIN live in Jetpack DataStore Preferences (`wakemotion_prefs`).
- **Sensor Processing:** All accelerometer, gyroscope, step, rotation, and barometer signals are processed purely in RAM inside `SensorFusionEngine` / `MotionClassifier` and are never transmitted externally.
- **Lock-Screen & PIN Controls:** Private notes can be locked with a 4-digit PIN and redacted on the lock screen (`hideLockedNotesOnLockScreen`) as well as omitted from home screen widgets (`ChecklistWidgetProvider`).
- **User Data Ownership:** Settings provides one-tap **JSON Backup Export** (copied to clipboard), **JSON Import**, and **Delete All Personal Data** (`WakeMotionRepository.clearAllData`).
- **Android Auto Backup Disclosure:** `android:allowBackup="true"` is enabled in `AndroidManifest.xml`, meaning Android's OS-level Google Drive Auto Backup may back up local app data depending on the user's device backup settings.

---

## 7. Technical Documentation

### Tech Stack & Build Configuration

| Component | Technology / Version |
|---|---|
| Language | Kotlin (`2.4.21`) |
| UI Framework | Jetpack Compose (BOM `2024.09.00`) + Material 3 + Material Icons Extended |
| Architecture | MVVM + Single-Activity Navigation Compose (`2.8.9`, type-safe `@Serializable` routes) |
| Local Database | Room (`2.7.0`) with KSP (`2.3.14`) |
| Preferences & Serialization | DataStore Preferences (`1.1.7`), `kotlinx-serialization-json` (`1.8.1`) |
| Concurrency | Kotlin Coroutines (`1.10.2`) & `StateFlow` / `Flow` |
| SDK Levels | `minSdk = 24` (Android 7.0), `compileSdk = 36`, `targetSdk = 36` |
| Gradle / AGP | Android Gradle Plugin `9.1.1`, Java `11` toolchain |
| Testing | JUnit `4.13.2`, Coroutines Test `1.10.2`, Robolectric `4.16.1`, Compose UI Test |

*(Note: All cloud/optional template dependencies such as Firebase, Retrofit, Coil, and CameraX are commented out in `app/build.gradle.kts` and are not compiled into WakeMotion.)*

### Hardware Requirements
- Android 7.0 (API 24) or newer.
- **Accelerometer (`TYPE_ACCELEROMETER`)** required for physical motion challenges; **Gyroscope** and **Step Detector** strongly recommended for strict anti-cheat accuracy; **Barometer** optional for Stairs elevation verification.
- Audio speaker or connected audio output + vibrator motor for full multi-modal ringing.

### Directory Structure

```text
WakeMotion/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── res/
│   │   ├── drawable/                  # Adaptive foreground & vector drawables
│   │   ├── font/                      # inter.ttf, jetbrains_mono.ttf, silkscreen.ttf
│   │   ├── mipmap-*/                  # Official WakeMotion launcher icons
│   │   ├── raw/                       # 30 built-in offline alarm WAV tracks
│   │   ├── values/                    # strings.xml, themes, colors
│   │   └── xml/                       # 10 AppWidget provider metadata definitions
│   └── java/com/example/
│       ├── MainActivity.kt            # Entry activity, PIN gate, Navigation host
│       ├── WakeMotionApp.kt           # Application singleton & notification channels
│       ├── alarm/
│       │   ├── AlarmAudioEngine.kt        # MediaPlayer, fade-in, call ducking, vibration, <1Hz flash
│       │   ├── AlarmForegroundService.kt  # mediaPlayback FGS, timeout handler, missed alarm logging
│       │   ├── AlarmReceiver.kt           # BroadcastReceiver for triggers, snooze, boot/time events
│       │   ├── AlarmRingingActivity.kt    # Lock-screen AMOLED UI, challenges, Emergency/Bypass flows
│       │   ├── AlarmScheduler.kt          # Exact AlarmManager scheduling & verification
│       │   ├── PermissionStatusManager.kt # 8-point permission & OEM audit
│       │   └── RingtonePreviewController.kt # Audio preview & custom URI access validation
│       ├── data/
│       │   ├── local/                 # WakeMotionDatabase, Entities, DAO, SettingsDataStore
│       │   └── repository/            # WakeMotionRepository (stats, insights, JSON backup, schedule)
│       ├── domain/model/
│       │   └── WakeMotionModels.kt    # Challenges, Outcomes, Difficulties, Ringtones, Preferences
│       ├── sensor/
│       │   ├── MotionClassifier.kt        # Multi-axis window features, state machines & anti-cheat
│       │   ├── SensorCapabilityManager.kt # Hardware sensor detection & health rating
│       │   └── SensorFusionEngine.kt      # SensorEventListener orchestration & calibration capture
│       ├── ui/
│       │   ├── components/            # DotMatrixText, BentoCard, WheelTimePicker, Motion widgets
│       │   ├── navigation/            # WakeMotionRoutes.kt
│       │   ├── screens/               # Dashboard, Alarms, Editor, Notes, History, Stats, Settings, Diagnostics
│       │   ├── theme/                 # Color.kt, Type.kt, Theme.kt, MotionSystem.kt
│       │   └── viewmodel/             # WakeMotionViewModel.kt
│       └── widgets/
│           └── WidgetProviders.kt     # 10 AppWidgetProviders + WidgetUpdater
├── app/src/test/java/com/example/     # Unit & Robolectric test suites
├── docs/screenshots/CAPTURE_GUIDE.md  # ADB screenshot checklist
├── build.gradle.kts
├── settings.gradle.kts
└── gradle/libs.versions.toml
```

### Sensor Fusion & Anti-Cheat Architecture
`SensorFusionEngine` collects events at `SENSOR_DELAY_GAME` and forwards calibrated gravity, linear acceleration, gyroscope, rotation-vector tilt, hardware step pulses, and barometric pressure samples into `MotionClassifier`:
1. **Gravity & Frame Projection:** Accelerometer vectors are decomposed into vertical projection (along gravity) and orthogonal horizontal magnitude so detection works regardless of how the phone sits in a hand or pocket.
2. **Dynamic Noise Floor:** Automatically calibrates ambient baseline motion when stationary.
3. **Windowed Feature Extraction (~1 second sliding window):** Computes linear RMS, vertical vs. horizontal RMS energy ratio, gyroscope RMS, peak jerk, and dominant-axis sign reversals.
4. **Classification-First State Machines:**
   - **Squats:** Enforces `STANDING_STABLE -> DESCENDING -> BOTTOM_TRANSITION -> ASCENDING -> STABILIZING`, checking minimum descent/ascent impulses, minimum/maximum cycle duration (`950 ms – 6600 ms` default or per-user calibrated window), vertical dominance ratio (`>= 1.15`), and anchor tilt drift (`<= 0.42–0.55`). Rapid shakes, rotation spikes, or premature snap-backs reset the state and increment `rejectedReps`.
   - **Jumps:** Requires vertical takeoff impulse -> near-zero-G airborne window (`30–420 ms` / `rawMag < 5.9`) -> landing impact after `>= 65 ms` airborne.
   - **Running vs. Walking / Wrist Shake:** Enforces `132–275` spm cadence and `verticalEnergyRatio >= 0.72` for Run, flagging high-frequency horizontal/gyro oscillations above `290` spm as wrist-shaking cheats.
   - **Stairs:** Cross-checks step activity against `TYPE_PRESSURE` altitude gain (`>= 0.14 m`) to flag passive elevator movement when altitude changes without gait impulses.

---

## 8. Installation & Setup

### Prerequisites
- **JDK 11+** (or Android Studio Ladybug / Meerkat+)
- **Android SDK** with Build Tools and Platform **API 36** (and `minSdk 24` emulator or physical device)
- **ADB** (included with Android SDK Platform-Tools)

### Clone & Configure
```bash
git clone <repository-url>
cd WakeMotion
```
- **No API keys or Firebase configuration are required.** WakeMotion runs entirely offline with no backend setup.
- Ensure Android SDK environment variables (`ANDROID_HOME` / `ANDROID_SDK_ROOT`) or Android Studio's SDK settings point to your local Android SDK installation.

### Build Debug & Release APKs
```bash
# Build debug APK
./gradlew :app:assembleDebug

# Output location:
# app/build/outputs/apk/debug/app-debug.apk
```

To build a release APK (configure your own signing config if distributing outside debug builds):
```bash
./gradlew :app:assembleRelease
```

### Install on an Emulator or Physical Device
```bash
# Verify target device is connected
adb devices

# Build and install directly
./gradlew :app:installDebug

# Or install an already-built APK
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Run Unit Tests
```bash
# Run core MotionClassifier & WakeMotion domain unit tests
./gradlew :app:testDebugUnitTest \
  --tests "com.example.MotionClassifierTest" \
  --tests "com.example.WakeMotionLogicTest" \
  --tests "com.example.ExampleUnitTest"
```

*(Note: `ExampleRobolectricTest` uses Robolectric 4.16.1, which requires local Android SDK platform jars or Maven artifact resolution for Android framework dependencies if executed offline.)*

### Granting Required Permissions After First Launch
On first launch, follow **Alarm Readiness Setup** (or open **Settings -> Permission Center**) to grant:
1. Exact Alarms (`SCHEDULE_EXACT_ALARM`)
2. Notifications (`POST_NOTIFICATIONS`)
3. Full-Screen Intent (`USE_FULL_SCREEN_INTENT` on Android 14+)
4. Physical Activity Recognition (`ACTIVITY_RECOGNITION`)
5. Unrestricted Battery Optimization
6. *(Optional)* Do Not Disturb Access if using alarms with *Bypass DND* enabled

---

## 9. Troubleshooting

| Issue | Likely Cause | Recommended Fix |
|---|---|---|
| **Alarm does not open full screen when locked** | `USE_FULL_SCREEN_INTENT` denied (Android 14+) or notifications disabled | Open **Settings -> Permission Center -> Full-Screen Alarm Access** and enable Full Screen Notifications |
| **Alarm rings late or misses overnight** | Aggressive OEM battery saver or missing Exact Alarm permission | Grant **Exact Alarm** and set Battery to **Unrestricted**; enable **Auto-Start** on Xiaomi/Oppo/Vivo/OnePlus/Huawei/Samsung; run **Alarm Diagnostics -> Test Alarm** |
| **Squats / Jumps rejected ("Phone shaking detected" or "Adjust phone position")** | Holding phone loosely in hand while swinging wrist, or moving too fast (`< 950 ms`) | Hold phone vertically against chest or inside a snug pocket, pause briefly while standing, squat slowly down and up, or run **Sensor Calibration & Practice** |
| **Walk / Stairs not counting steps** | `ACTIVITY_RECOGNITION` permission denied or device lacks hardware step sensor | Grant Physical Activity permission in **Permission Center**; WakeMotion automatically falls back to accelerometer gait detection if hardware step sensors are missing |
| **Stairs shows "Elevator movement detected"** | Barometer detects smooth vertical pressure shift without walking impact | Take deliberate steps while ascending/descending; if your device barometer is erratic, switch challenge via **Switch to Cognitive** during an alarm |
| **Alarm quiet during a phone call** | Intentional call safety ducking (`AudioFocus` / `MODE_IN_CALL`) | WakeMotion automatically lowers alarm gain and pauses harsh vibration during active phone calls, restoring volume once the call ends |
| **Cannot edit Strict Mode or Challenge settings** | An alarm is currently active (`ActiveAlarmSessionHolder.isActive`) | Complete, snooze, bypass, or stop the active alarm first; challenge weakening is intentionally blocked while an alarm is ringing |
| **App force-stopped or phone powered off** | Android OS blocks all app alarms after user Force Stop or power-off | Avoid force-stopping WakeMotion from App Info; keep device powered on |

---

## 10. Known Limitations

- **Hardware Sensor Variance:** Motion accuracy depends on device sensor quality and sampling rate. Low-end devices without a gyroscope or hardware step detector rely on accelerometer-only heuristics, which are more sensitive to phone placement and carry a higher false-positive or false-negative rate.
- **Anti-Cheat Boundaries:** Multi-sensor phase and orientation checks block common cheats (such as wrist shaking during squats or riding an elevator during stairs), but no client-side smartphone sensor pipeline can prevent every conceivable physical simulation or external manipulation.
- **OS & Power Constraints:** Like all third-party Android alarm apps, WakeMotion cannot ring when the device is powered off, when battery dies completely, or after a user explicitly executes **Force Stop** in Android Settings. Aggressive OEM background managers may still kill processes if background restrictions are not disabled manually.
- **Barometric Sensitivity:** `TYPE_PRESSURE` altitude detection in the Stairs challenge is sensitive to rapid ambient pressure drafts (HVAC/wind) when a device has a noisy barometer; users without barometers fall back to cadence-gated step detection without elevation verification.
- **Auto-Backup Setting:** `android:allowBackup="true"` is currently declared in `AndroidManifest.xml`, so OS-managed cloud backup follows the user's device settings.

---

## 11. License & Usage

**No `LICENSE` file is currently present in this repository.**

Until an explicit open-source or proprietary license file is added by the project maintainer, standard default copyright rules apply and redistribution or modification terms are unspecified.
