# GameDialer

Android Phone & Dialer app with **Game Mode Floating Call Banner**, **Full-Screen Call Manager**, **KernelSU / Root 2-Way Call Recording (`VOICE_CALL`)**, **Auto Game Detection**, **Notification Panel Banner Card**, **Ear Proximity Screen Off/On**, **Optional Firebase Sign-In / Sign-Up**, and **Google Contacts Import**.

**Creator:** Delwar Hussain ([@delwarcracker](https://github.com/delwarcracker))

## Features
- **Game Mode (ON):** Incoming and ongoing calls stay as a compact draggable floating banner (`Answer`, `Decline/End`, `Mute`, `Speaker`) — never interrupts gameplay with full-screen UI.
- **Auto Game Detection:** Automatically enables Game Mode when a game launches and turns it OFF when you close/exit the game (`UsageStatsManager` + `CallRecorderAccessibilityService`).
- **Full-Screen Mode (Game Mode OFF):** Sharp large-button dialer call UI with `Add Call`, `Record`, `Hold`, `Swap`, `Merge`, `Keypad`, `Speaker`, `Mute`, and `SMS Reply`.
- **Notification Panel Banner:** Matching custom `RemoteViews` banner card in the notification shade in both Game Mode ON and OFF.
- **Ear Proximity Sensor:** Automatically turns screen OFF near your ear and ON when moved away (`PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK`).
- **Call Recording (KernelSU & Non-Root Fallback):**
  - Rooted / KernelSU module installs into `/system/priv-app` with `CAPTURE_AUDIO_OUTPUT` for direct 2-way `VOICE_CALL` recording.
  - Non-root fallback supports `VOICE_RECOGNITION` via Accessibility Helper + Auto Loudspeaker option.
- **Call History & Recordings:** Dedicated `Recordings` tab + Call History `(i)` details screen with seekable in-app audio player.
- **Contacts & Optional Firebase Account:** Unlimited contact loading, saved contact name priority over carrier CNAP identification names, optional Firebase Email/Google Sign-In & Sign-Up, and direct Google `.vcf`/`.csv` + account sync import.
- **Built-in Updater:** Checks `update.json` on GitHub and offers one-tap download for both the latest `.apk` and latest KernelSU `.zip`.

## Releases & Installation
Download the latest files from [GitHub Releases](https://github.com/delwarcracker/GameDialer/releases/latest):
- **Rooted Phones (KernelSU / Magisk):** Flash `GameDialer-v*-KernelSU.zip` in KernelSU Manager → Modules → Install, then reboot.
- **Non-Rooted Phones / Direct Update:** Install `GameDialer-v*-release.apk`.
