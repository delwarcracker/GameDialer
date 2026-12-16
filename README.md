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
    <a href="https://github.com/delwarcracker/GameDialer/releases/download/v3.2/GameDialer-v3.2-release.apk"><strong>⬇️ Download APK (Non-Root)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/releases/download/v3.2/GameDialer-v3.2-KernelSU.zip"><strong>⬇️ Download Root Module (.zip)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/releases/latest"><strong>🚀 Latest Release (v3.2)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/releases"><strong>📦 All Releases</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/blob/main/CHANGELOG.md"><strong>📝 Changelog</strong></a>
  </p>
</div>

> **🔥 Highlighted Core Purpose:** Normal dialers interrupt your game with a full-screen incoming call. **GameDialer v3.2** keeps calls inside an iOS-style **Punch-Hole Dynamic Island** (top-center in both portrait & landscape) while gaming (`Game Mode ON`), auto-detects when games open/close, supports **Dual-SIM, Speed Dial & Group Call Merging (2–4+ Callers Conversation Mode)**, records **2-way calls** (KernelSU Root & Non-Root) inline with call history, blocks fraud with **Caller ID + Spam/Scam Warnings + Call Screening**, and manages **Voicemail** — all with `allowBackup="false"` and SHA-256 verified OTA updates.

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
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/calls-dialpad.jpg" alt="Calls & Dialpad" width="210" />
      <br /><strong>Calls &amp; T9 Dialpad</strong>
    </td>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/game-mode-setup.jpg" alt="Game Mode, Themes & Setup" width="210" />
      <br /><strong>Game Mode, Themes &amp; Setup</strong>
    </td>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/recordings.jpg" alt="Call Recordings & Settings" width="210" />
      <br /><strong>2-Way Recording &amp; Voicemail</strong>
    </td>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/about-updater.jpg" alt="About & Direct Updater" width="210" />
      <br /><strong>In-App Direct Updater</strong>
    </td>
  </tr>
</table>

---

## ✨ Main Highlighted Features

### 🎮 Gaming & Call Experience
- **Punch-Hole Dynamic Island (`Game Mode`)** — Wraps cleanly around the camera cutout in Portrait and stays centered at the Top in Landscape with zero status-bar overlap; expandable glass capsule & floating pill with live `30fps` waveform, `Answer`, `Decline/End`, `Mute`, `Speaker`, `Record`, `Full-Screen` expand, **Call Waiting** (`Decline` / `Hold & Answer`), and **Multi-Call** (`Swap` / `Merge`) controls (`Quick Settings Tile` supported).
- **Hardened Auto Game Detection** — Detects foreground games cleanly (`UsageStatsManager` + real-time Accessibility check), restores prior settings on exit/reboot/process death, filters out system apps, and toggles Game Mode automatically.
- **Full-Screen Liquid Glass Call UI (`Game Mode OFF`)** — Responsive Portrait & Landscape two-pane layout with swipe-up shrink-to-island morph animation, **Contact-Backed Add Call Sheet** (photos, Favorites, T9 keypad), **Conference Participant Split/Disconnect**, `Hold`, `Swap`, `DTMF Keypad`, `Record`, `Speaker`, `Mute`, **Custom Quick-Reply SMS Templates**, and **1-Tap Voicemail Decline**.
- **5 Obsidian & Liquid Glass Themes** — Instant switching between **Obsidian**, **Emerald**, **Ocean**, **Violet**, and **Crimson**.
- **Dual-SIM & Speed Dial Support** — Smart SIM picker dialog, SIM badges in history & add-call, long-press `1` Voicemail & `2`–`9` Speed Dial slots.
- **Notification Shade, Missed-Call Actions & Proximity Controls:**
  - Matching Android 14/15 `CallStyle` controls, **Waiting Call** notification actions, background **Missed-Call** notifications (`Call Back` / `Message`), Volume/Power incoming call silence, and ear proximity screen-off.

### 🛡️ Caller ID, Spam Scoring, Scam Protection & Screening (`New in v3.0`)
- **Offline Privacy-First Caller ID Database (Room DB):** Pre-seeded with verified public helplines (`1930` Cybercrime, `112`, `100`, `108`, `1091`, `139`, `198`), TRAI `140` / `160` telemarketing & BFSI series, toll-free prefixes, India STD/mobile & international region lookup, plus custom Caller ID tagging inside **`(i)`**.
- **Real-Time Spam Scoring (`0–100%`) & Scam Warnings:** Multi-signal engine scores telemarketing prefixes, high-risk international VoIP/Wangiri prefixes, spoof digit patterns, 30-minute robocall bursts, and user reports — showing **`SCAM ALERT` / `SCAM RISK` / `SPAM %`** warnings on **Incoming Full-Screen**, **Floating Banner**, **Notifications**, **Call History**, and **`(i)` Call Detail**.
- **Automated Call Screening (`CallScreeningService`):** Screens incoming calls **before ringing** with 4 configurable policies (`Off`, `Block High-Risk Scam & Blocked`, `Silence Suspected Spam`, `Screen All Unknown Callers`) plus 1-tap `Block`, `Report Scam`, and `Mark Safe`.

### 📞 Contacts, Call History, Recording & Voicemail
- **Universal Contact Photos & Storage Picker (`New in v3.1`):** Loads high-res & thumbnail contact avatars reliably everywhere, lets you save new contacts directly to **Google**, **SIM**, or **Phone** storage, and provides an **A–Z Jump Rail** + **Favorites** filter.
- **Grouped Call History & `(i)` Inline Recordings (`Improved in v3.1`):** Combines repeated calls into one row `(5)`, supports swipe-to-call / swipe-to-delete + filter chips (`All`, `Missed`, `Incoming`, `Outgoing`, `Spam`), and tapping **`(i)`** opens the chronological timeline with **call recordings merged inline directly under each matching call** (play, share via `FileProvider`, delete).
- **2-Way Call Recording & Built-In Audio Player:**
  - **Root (`KernelSU / Magisk`):** Installs into `/system/priv-app` with `CAPTURE_AUDIO_OUTPUT` for internal 2-way `VOICE_CALL` recording.
  - **Non-Root Fallback:** Supports `VOICE_RECOGNITION` / `MIC` recording with Accessibility Helper & Auto-Speaker toggle.
- **Voicemail Inbox & Custom Greeting:** Carrier Visual Voicemail sync (`VoicemailContract`), custom text & audio greeting recorder, voice memo recorder, Play/Stop, Mark Read, Delete, and 1-tap Voicemail Greeting decline.
- **Unlimited Contacts, Fixed T9 Dialpad & Optional Sync:** Loads full contact lists without caps, keeps T9 search active when collapsing the keypad sheet, prioritizes saved names over carrier CNAP, includes Paste/Copy/Clear, and supports optional **Firebase Sign-In/Sign-Up** + **Google / `.vcf` / `.csv` Contacts Import**.

### 🔄 Instant Updates, Architecture & Security
- **SHA-256 Verified In-App Direct Updater:** Resolves `/releases/latest` without CDN delay, verifies **SHA-256 checksums** before launching installer, downloads APK/Root `.zip` straight to `Download/`, and updates natively in KernelSU/Magisk.
- **Modular Clean Architecture & Safe Room DB:** Separated into **MVVM (`DialerViewModel` + `DialerRepository` + `DialerNavHost`)**, **Safe Non-Destructive Room Migrations (`GameDialerDatabase`)**, and **WorkManager (`CallLogAndRecordingSyncWorker`, `GameModeMaintenanceWorker`)**.
- **Public Repository Privacy:** Private source code, Firebase configurations (`google-services.json`), and signing credentials are excluded from public GitHub; this repo hosts verified releases, OTA manifests, and documentation ([SECURITY.md](SECURITY.md)).

---

## 📥 Installation Guide (Choose Your Version)

| Device Type | Which File to Download | How to Install |
| :--- | :--- | :--- |
| **Non-Rooted Phone** *(Normal Android)* | [`GameDialer-v3.2-release.apk`](https://github.com/delwarcracker/GameDialer/releases/download/v3.2/GameDialer-v3.2-release.apk) | Install the APK directly, open **Setup**, and set GameDialer as your **Default Phone App**. |
| **Rooted Phone** *(KernelSU / Magisk)* | [`GameDialer-v3.2-KernelSU.zip`](https://github.com/delwarcracker/GameDialer/releases/download/v3.2/GameDialer-v3.2-KernelSU.zip) | Flash the `.zip` in **KernelSU / Magisk Manager → Modules → Install**, then reboot. Future module updates appear directly in Modules! |

### Recommended Setup Checklist (Especially Non-Root Vivo / iQOO / Xiaomi / Realme)
1. Open **Setup** tab → set **Default phone app**, **Automated call screening**, and allow **Phone / Contacts / Notifications**.
2. Enable **Display over other apps** (for the floating Game Mode call banner).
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

- 🚀 [**Open Latest Release (`v3.2` — Build 23)**](https://github.com/delwarcracker/GameDialer/releases/latest) — Direct APK & KernelSU `.zip` downloads + full release notes
- 🕒 [**View All Releases & Exact Timestamps**](https://github.com/delwarcracker/GameDialer/releases) — Check when each version (`v3.2`, `v3.1`, `v3.0`, `v2.9`…) was published

---

## 👨‍💻 Creator

**Delwar Hussain** — GitHub: [@delwarcracker](https://github.com/delwarcracker)
