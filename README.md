<div align="center">
  <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/icon.png" alt="GameDialer Icon" width="110" height="110" />
  <h1>GameDialer</h1>
  <p><strong>Never lose a game to an incoming full-screen call again.</strong></p>
  <p>
    An iOS Liquid Glass Phone &amp; Dialer built for gamers — incoming calls stay inside a compact, draggable <strong>Floating Top Call Banner</strong> with Mute &amp; Loudspeaker controls during gameplay, switch cleanly to a sharp <strong>Full-Screen Call UI</strong> when you exit games, and protect you with built-in <strong>Caller ID, Spam/Scam Alerts, Automated Call Screening &amp; Voicemail</strong>.
  </p>
  <p>
    <a href="https://github.com/delwarcracker/GameDialer/releases/latest">
      <img src="https://img.shields.io/github/v/release/delwarcracker/GameDialer?style=for-the-badge&color=00D65B&label=Latest%20Release" alt="Latest Release" />
    </a>
    <a href="https://github.com/delwarcracker/GameDialer/releases">
      <img src="https://img.shields.io/github/release-date/delwarcracker/GameDialer?style=for-the-badge&color=38BDF8&label=Released" alt="Release Timestamp" />
    </a>
    <a href="https://github.com/delwarcracker/GameDialer/releases">
      <img src="https://img.shields.io/github/downloads/delwarcracker/GameDialer/total?style=for-the-badge&color=A855F7&label=Downloads" alt="Total Downloads" />
    </a>
  </p>
  <p>
    <a href="https://github.com/delwarcracker/GameDialer/releases/download/v3.8/GameDialer-v3.8-release.apk"><strong>⬇️ Download APK (Non-Root)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/releases/download/v3.8/GameDialer-v3.8-KernelSU.zip"><strong>⬇️ Download Root Module (.zip)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/releases/latest"><strong>🚀 Latest Release (v3.8)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/releases"><strong>📦 All Releases</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/blob/main/CHANGELOG.md"><strong>📝 Changelog</strong></a>
  </p>
</div>

> **🔥 Highlighted Core Purpose (`v3.8` — Build 29):** Normal dialers interrupt your game with a full-screen incoming call. **GameDialer v3.8** routes incoming calls straight into the **Punch-Hole Dynamic Island** during active games (zero full-screen flash), supports **Worldwide 55+ Country Spam Protection**, offers **9 Signature Themes** (**Obsidian** default free + **Pitch Black, Cyber Mint, Abyssal, Synthwave, Crimson, 24K Noir, Aurora, Solaris** unlocked for 24h via rewarded ads), fixes dialpad IME/scroll glitches, delivers reliable **Full-Screen Incoming Call UI & Continuous Ringtone**, integrates **Android Auto & Wear OS** call controls, backs up settings & region preferences to **Google Drive**, protects recordings with **AES-256-GCM + PBKDF2 Vault PIN**, and verifies every OTA update with SHA-256.

---

## 🎯 Why GameDialer? (Main Purpose)

On Android, standard dialers hijack the entire screen whenever a call arrives — minimizing your game, breaking touch controls, or causing frame drops in **BGMI, PUBG, Free Fire, COD Mobile, Genshin Impact, and other games**.

**GameDialer solves this cleanly:**
- **While Gaming (Game Mode ON):** Incoming & ongoing calls stay inside a sleek **Floating Top Banner** (`Answer`, `Decline/End`, `Mute`, `Loudspeaker`, `Minimize Pill`) right above your game — **zero full-screen interruption**.
- **Auto Game Detection:** Automatically turns **Game Mode ON** when a game launches, and turns it **OFF** when you exit back to normal apps.
- **When Not Gaming (Game Mode OFF):** Opens a crisp **Full-Screen Liquid Glass Call UI** (`Add Call`, `Hold`, `Swap`, `Merge`, `Keypad`, `Record`, `Speaker`, `Mute`, `Quick SMS / Voicemail Decline`).

---

## 📸 Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/calls-dialpad.jpg" alt="Calls & Dialpad" width="210" />
      <br /><strong>Calls &amp; T9 Dialpad</strong>
    </td>
    <td align="center" width="33%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/calls-history.jpg" alt="Smart Call History & Spam Screening" width="210" />
      <br /><strong>Call Log &amp; Spam Shield</strong>
    </td>
    <td align="center" width="33%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/appearance-themes.jpg" alt="Themes, Quick SMS & Drive Backup" width="210" />
      <br /><strong>Themes &amp; Cloud Backup</strong>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/setup-overview.jpg" alt="Setup & Control Center" width="210" />
      <br /><strong>Setup &amp; Game Mode Hub</strong>
    </td>
    <td align="center" width="33%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/permissions-privacy.jpg" alt="Permissions & Privacy" width="210" />
      <br /><strong>Permissions &amp; Privacy</strong>
    </td>
    <td align="center" width="33%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/recording-vault.jpg" alt="Encrypted Call Vault PIN" width="210" />
      <br /><strong>Encrypted Vault PIN Gate</strong>
    </td>
  </tr>
</table>

---

## ✨ Main Highlighted Features

### 🎮 Gaming & Call Experience
- **Punch-Hole Dynamic Island (`Game Mode`)** — Wraps cleanly around the camera cutout in Portrait and stays centered at the Top in Landscape with zero status-bar overlap; expandable glass capsule & floating pill with live `30fps` waveform, `Answer`, `Decline/End`, `Mute`, `Speaker`, `Record`, `Full-Screen` expand, **Call Waiting** (`Decline` / `Hold & Answer`), and **Multi-Call** (`Swap` / `Merge`) controls (`Quick Settings Tile` supported).
- **Hardened Auto Game Detection** — Detects foreground games cleanly (`UsageStatsManager` + real-time Accessibility check), restores prior settings on exit/reboot/process death, filters out system apps, and toggles Game Mode automatically.
- **Full-Screen Liquid Glass Call UI (`Game Mode OFF`)** — Responsive Portrait & Landscape two-pane layout with swipe-up shrink-to-island morph animation, **Contact-Backed Add Call Sheet** (photos, Favorites, T9 keypad), **Conference Participant Split/Disconnect**, `Hold`, `Swap`, `DTMF Keypad`, `Record`, `Speaker`, `Mute`, **Custom Quick-Reply SMS Templates**, and **1-Tap Voicemail Decline**.
- **9 Signature Obsidian, Pitch Black & Atmospheric Themes** — **Obsidian (`Stealth AMOLED`)** is free by default, while **Pitch Black**, **Cyber Mint**, **Abyssal**, **Synthwave**, **Crimson**, **24K Noir**, **Aurora**, and **Solaris** unlock for **24 hours** via 3 rewarded ads and automatically revert to **Obsidian** when expired.
- **Dual-SIM & Speed Dial Support** — Smart SIM picker dialog, SIM badges in history & add-call, long-press `1` Voicemail & `2`–`9` Speed Dial slots.
- **Notification Shade, Missed-Call Actions & Proximity Controls:**
  - Matching Android 14/15 `CallStyle` controls, **Waiting Call** notification actions, background **Missed-Call** notifications (`Call Back` / `Message`), Volume/Power incoming call silence, and ear proximity screen-off.

### 🛡️ Caller ID, Live Community Spam Sync, Scam Protection & Screening (`Upgraded in v3.3`)
- **Offline Privacy-First Caller ID Database (Room DB) + Live Cloud Firestore Community Sync (`New in v3.3`):** Pre-seeded with verified public helplines (`1930` Cybercrime, `112`, `100`, `108`, `1091`, `139`, `198`), TRAI `140` / `160` telemarketing & BFSI series, toll-free prefixes, India STD/mobile & international region lookup, custom Caller ID tagging inside **`(i)`**, and real-time authenticated community spam reporting & consensus sync backed by Cloud Firestore rules.
- **Real-Time Spam Scoring (`0–100%`) & Scam Warnings:** Multi-signal engine scores telemarketing prefixes, high-risk international VoIP/Wangiri prefixes, spoof digit patterns, 30-minute robocall bursts, and community consensus reports — showing **`SCAM ALERT` / `SCAM RISK` / `SPAM %`** warnings on **Incoming Full-Screen**, **Floating Banner**, **Notifications**, **Call History**, and **`(i)` Call Detail**.
- **Automated Call Screening (`CallScreeningService`) & Post-Call Summary (`New in v3.3`):** Zero-network `CallScreeningService` evaluates incoming calls **before ringing** (`Allow All`, `Warning Only`, `Smart Blocking`, `Maximum Protection`), while the unlocked **Post-Call Summary Sheet** gives 1-tap Call Back, Details/Save, WhatsApp, Report Spam / Mark Safe, and Listen Recording.

### 🔒 Vault PIN, Google Drive Backup, Contacts, Call History & Recording (`New in v3.3`)
- **Lock-Screen Full-Screen Incoming Call + Swipe-to-Answer:** Wakes locked screens directly into Full-Screen Call UI (never degrading to tiny lock-screen notifications unless Game Mode is active), with an optional pocket-safe **Swipe-to-Answer / Decline Dock**.
- **4-Digit Recording Vault PIN & Email Recovery:** Keeps call history rows, timestamps, durations, and inline recordings visible while requiring your Vault PIN once per session before playing, seeking, sharing, or deleting audio (auto-relocks on app exit); includes mandatory Firebase Email binding, Forgot-PIN email verification/reset, and Setup Current-PIN + Remove confirmations.
- **Per-User Google Drive Backup & Restore:** Back up and restore Spam Rules, Caller-ID tags, Speed Dial, Quick SMS templates, and dialer preferences to your own Google Drive (`GameDialer-Backup.json`) or portable Local JSON files (**Setup → Appearance**).
- **Universal Contact Photos, Storage Picker & Compact Duplicate Merger:** Loads high-res & thumbnail contact avatars reliably everywhere, saves new contacts directly to **Google**, **SIM**, or **Phone** storage, and cleans duplicate numbers in a compact one-tap **Merge** dialog.
- **Grouped Call History, Pro Player (`1x/1.5x/2x`), Search & WhatsApp/Telegram Shortcuts:** Combines repeated calls into one row `(5)`, opens chronological call history + inline recordings + **WhatsApp / Telegram** quick chat actions inside **`(i)`**, and features recording Search + interactive Seekbar + speed controls.
- **2-Way Call Recording & Voicemail:**
  - **Root (`KernelSU / Magisk`):** Installs into `/system/priv-app` with `CAPTURE_AUDIO_OUTPUT` for internal 2-way `VOICE_CALL` recording.
  - **Non-Root Fallback:** Supports `VOICE_RECOGNITION` / `MIC` recording with Accessibility Helper & Auto-Speaker toggle.
- **Voicemail Inbox & Custom Greeting:** Carrier Visual Voicemail sync (`VoicemailContract`), custom text & audio greeting recorder, voice memo recorder, Play/Stop, Mark Read, Delete, and 1-tap Voicemail Greeting decline.
- **Unlimited Contacts, Fixed T9 Dialpad & Dynamic Island Theme Sync:** Loads full contact lists without caps, keeps T9 search active when collapsing the keypad sheet, syncs Dynamic Island accents across all 5 Obsidian themes, and supports **Google / `.vcf` / `.csv` Contacts Import**.

### 🔄 Instant Updates, Architecture & Security
- **SHA-256 Verified In-App Direct Updater:** Resolves `/releases/latest` without CDN delay, verifies **SHA-256 checksums** before launching installer, downloads APK/Root `.zip` straight to `Download/`, and updates natively in KernelSU/Magisk.
- **Modular Clean Architecture & Safe Room DB:** Separated into **MVVM (`DialerViewModel` + `DialerRepository` + `DialerNavHost`)**, **Safe Non-Destructive Room Migrations (`GameDialerDatabase`)**, and **WorkManager (`CallLogAndRecordingSyncWorker`, `GameModeMaintenanceWorker`)**.
- **Public Repository Privacy:** Private source code, Firebase configurations (`google-services.json`), and signing credentials are excluded from public GitHub; this repo hosts verified releases, OTA manifests, and documentation ([SECURITY.md](SECURITY.md)).

---

## 📥 Installation Guide (Choose Your Version)

| Device Type | Which File to Download | How to Install |
| :--- | :--- | :--- |
| **Non-Rooted Phone** *(Normal Android)* | [`GameDialer-v3.8-release.apk`](https://github.com/delwarcracker/GameDialer/releases/download/v3.8/GameDialer-v3.8-release.apk) | Install the APK directly — on first launch the **Setup Screen** guides you through required permissions & **Allow Restricted Settings** (`App Info → ⋮`). |
| **Rooted Phone** *(KernelSU / Magisk)* | [`GameDialer-v3.8-KernelSU.zip`](https://github.com/delwarcracker/GameDialer/releases/download/v3.8/GameDialer-v3.8-KernelSU.zip) | Flash the `.zip` in **KernelSU / Magisk Manager → Modules → Install**, then reboot. Future module updates appear directly in Modules! |

### Recommended Setup Checklist (Especially Non-Root Vivo / iQOO / Xiaomi / Realme)
1. On **first launch**, use the guided **Welcome to GameDialer Setup Screen** to set **Default phone app**, grant **Phone / Contacts / Notifications**, enable **Display over other apps**, and activate **Spam Screening**.
2. If Android 13–16 greys out Overlay, Usage Access, or Full-Screen Call toggles for a sideloaded APK, tap **Open App Info (⋮ → Allow Restricted Settings)** right on the Setup card.
3. Enable **Full-screen incoming calls** (`Android 14/15`).
4. On **iQOO / Vivo / Xiaomi / Oppo / Realme**, tap **Vivo/iQOO/OEM Call Fix** in Setup and turn ON **Display in background**, **Lock screen display**, **Autostart**, and **Battery → Unrestricted**.

---

## 📦 Releases & Latest Version

<p>
  <a href="https://github.com/delwarcracker/GameDialer/releases/latest">
    <img src="https://img.shields.io/github/v/release/delwarcracker/GameDialer?style=for-the-badge&color=00D65B&label=Latest%20Release" alt="Latest Release" />
  </a>
  <a href="https://github.com/delwarcracker/GameDialer/releases">
    <img src="https://img.shields.io/github/release-date/delwarcracker/GameDialer?style=for-the-badge&color=38BDF8&label=Released" alt="Release Timestamp" />
  </a>
</p>

- 🚀 [**Open Latest Release (`v3.8` — Build 29)**](https://github.com/delwarcracker/GameDialer/releases/latest) — Direct APK & KernelSU `.zip` downloads + full release notes
- 🕒 [**View All Releases & Exact Timestamps**](https://github.com/delwarcracker/GameDialer/releases) — Check when each version (`v3.8`, `v3.6`, `v3.5`, `v3.4`, `v3.3`, `v3.2`…) was published

---

## 👨‍💻 Creator

**Delwar Hussain** — GitHub: [@delwarcracker](https://github.com/delwarcracker)
