# WakeMotion Screenshot Capture Guide

Real screenshots of WakeMotion could not be captured directly in the cloud build container because ADB and an Android emulator are not available inside the server execution environment.

Use a local Android Emulator (API 34–36 recommended) or a connected physical Android device to capture live screenshots and save them into this `docs/screenshots/` directory using the exact filenames below.

## Capture Commands (ADB)

```bash
# 1. Verify connected device or running emulator
adb devices

# 2. Capture any current screen cleanly
adb exec-out screencap -p > docs/screenshots/<filename>.png
```

Tip: Populate realistic sample alarms, a couple of non-private notes/checklists, and a few history sessions beforehand so the dashboard, stats charts, and widgets show meaningful data without any personal details.

## Screenshot Checklist

| # | Filename | Screen / State | Route / Component |
|---|---|---|---|
| 1 | `01-onboarding.png` | Onboarding Experience | `WakeMotionRoute.Onboarding` |
| 2 | `02-permissions.png` | Permission Management & Audit | `WakeMotionRoute.PermissionSetup` |
| 3 | `03-dashboard-light.png` | Home Dashboard (Light Mode) | `WakeMotionRoute.Dashboard` |
| 4 | `04-dashboard-dark.png` | Home Dashboard (Dark Mode) | `WakeMotionRoute.Dashboard` |
| 5 | `05-alarms-list.png` | Alarm & Reminder List | `WakeMotionRoute.AlarmsList` |
| 6 | `06-alarm-editor.png` | Create / Edit Alarm & Time Wheel | `WakeMotionRoute.AlarmEditor` |
| 7 | `07-challenge-selection.png` | Activity Challenge Selection | `WakeMotionRoute.Challenges` |
| 8 | `08-ringing-amoled.png` | Active Alarm Lock-Screen (AMOLED) | `AlarmRingingActivity` |
| 9 | `09-challenge-squat.png` | Squat Challenge (Phase Tracking) | `AlarmRingingActivity` |
| 10 | `10-challenge-jump.png` | Jump Challenge (Airborne Tracking) | `AlarmRingingActivity` |
| 11 | `11-challenge-run.png` | Running Challenge (Cadence Tracking) | `AlarmRingingActivity` |
| 12 | `12-challenge-shake.png` | Phone Shake Challenge | `AlarmRingingActivity` |
| 13 | `13-cognitive-challenge.png` | Cognitive Challenge / Switch Dialog | `AlarmRingingActivity` |
| 14 | `14-challenge-complete.png` | Challenge Completion State | `AlarmRingingActivity` |
| 15 | `15-emergency-dismiss.png` | Emergency Dismissal & Bypass Guard | `AlarmRingingActivity` |
| 16 | `16-wakeup-verification.png` | Wake-Up Verification Prompt | `WakeMotionRoute.WakeUpVerification` |
| 17 | `17-notes-reminders.png` | Notes & Checklists | `WakeMotionRoute.NotesList` |
| 18 | `18-history-stats.png` | Statistics & Alarm History | `WakeMotionRoute.ProgressStats` / `AlarmHistory` |
| 19 | `19-settings.png` | Application Settings & Motion Controls | `WakeMotionRoute.Settings` |

Once the PNG files are added to `docs/screenshots/`, update Section 2 of the root `README.md` with standard Markdown image links (`![Screen](docs/screenshots/<filename>.png)`).
