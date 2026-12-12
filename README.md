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
    <a href="https://github.com/delwarcracker/GameDialer/releases/download/v3.0/GameDialer-v3.0-release.apk"><strong>⬇️ Download APK (Non-Root)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/releases/download/v3.0/GameDialer-v3.0-KernelSU.zip"><strong>⬇️ Download Root Module (.zip)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/releases/latest"><strong>🚀 Latest Release (v3.0)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/releases"><strong>📦 All Releases</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/blob/main/CHANGELOG.md"><strong>📝 Changelog</strong></a>
  </p>
</div>

> **🔥 Highlighted Core Purpose:** Normal dialers interrupt your game with a full-screen incoming call. **GameDialer** keeps calls inside a compact **Floating Top Banner** while gaming (`Game Mode ON`), auto-detects when games open/close, records **2-way calls** (KernelSU Root & Non-Root), blocks fraud with **Caller ID + Spam/Scam Warnings + Call Screening**, and manages **Voicemail** — all with `allowBackup="false"` privacy protection.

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
- **Floating Top Call Banner (`Game Mode`)** — Draggable Liquid Glass top banner + minimizable pill with `Answer`, `Decline/End`, `Mute`, and `Speaker`, keeping games uninterrupted (`Quick Settings Tile` supported).
- **Auto Game Detection** — Detects foreground games (`UsageStatsManager` + real-time Accessibility check) and toggles Game Mode automatically.
- **Full-Screen Liquid Glass Call UI (`Game Mode OFF`)** — Large high-contrast buttons for `Add Call`, `Hold / Resume`, `Swap`, `Merge Conference`, `DTMF Keypad`, `Record`, `Speaker`, `Mute`, and `Quick SMS / Voicemail Decline`.
- **5 iOS Liquid Glass Themes** — Instant switching between **Obsidian**, **Emerald**, **Ocean**, **Violet**, and **Crimson**.
- **Notification Shade & Native `CallStyle` Support** — Matching notification banner controls + Android 14/15 `CallStyle` & Heads-Up fallback so incoming calls reliably wake non-rooted OEM devices (iQOO, Vivo, Xiaomi, Realme, Oppo, Samsung, Pixel).
- **Smart Hardware & Proximity Controls:**
  - Press **Volume Up / Volume Down / Power** during an incoming call to silence ringtone & vibration immediately (respects Ring, Vibrate, Silent & DND).
  - Automatic screen-off near your ear (`PROXIMITY_SCREEN_OFF_WAKE_LOCK`).

### 🛡️ Caller ID, Spam Scoring, Scam Protection & Screening (`New in v3.0`)
- **Offline Privacy-First Caller ID Database (Room DB):** Pre-seeded with verified public helplines (`1930` Cybercrime, `112`, `100`, `108`, `1091`, `139`, `198`), TRAI `140` / `160` telemarketing & BFSI series, toll-free prefixes, India STD/mobile & international region lookup, plus custom Caller ID tagging inside **`(i)`**.
- **Real-Time Spam Scoring (`0–100%`) & Scam Warnings:** Multi-signal engine scores telemarketing prefixes, high-risk international VoIP/Wangiri prefixes, spoof digit patterns, 30-minute robocall bursts, and user reports — showing **`SCAM ALERT` / `SCAM RISK` / `SPAM %`** warnings on **Incoming Full-Screen**, **Floating Banner**, **Notifications**, **Call History**, and **`(i)` Call Detail**.
- **Automated Call Screening (`CallScreeningService`):** Screens incoming calls **before ringing** with 4 configurable policies (`Off`, `Block High-Risk Scam & Blocked`, `Silence Suspected Spam`, `Screen All Unknown Callers`) plus 1-tap `Block`, `Report Scam`, and `Mark Safe`.

### 📞 Contacts, Call History, Recording & Voicemail
- **Universal Contact Photos:** Loads high-res & thumbnail contact avatars reliably across **Incoming Full-Screen**, **Top Call Banner**, **Notifications**, **Call History**, **Contacts**, **T9 Dialpad**, and **`(i)` Detail**.
- **Smart Grouped Call History & `(i)` Full Timeline:** Combines repeated calls from a number into one clean row with count badge `(5)`, exact clock timestamp, and talk duration — tap **`(i)`** to inspect the complete chronological call timeline, total calls/talk-time summary, Caller ID/Scam controls, and call recordings.
- **2-Way Call Recording & Built-In Audio Player:**
  - **Root (`KernelSU / Magisk`):** Installs into `/system/priv-app` with `CAPTURE_AUDIO_OUTPUT` for internal 2-way `VOICE_CALL` recording.
  - **Non-Root Fallback:** Supports `VOICE_RECOGNITION` / `MIC` recording with Accessibility Helper & Auto-Speaker toggle.
- **Voicemail Inbox & Custom Greeting (`New in v3.0`):** Carrier Visual Voicemail sync (`VoicemailContract`), custom text & audio greeting recorder, voice memo recorder, Play/Stop, Mark Read, Delete, and 1-tap Voicemail Greeting decline.
- **Unlimited Contacts, T9 Dialpad & Optional Sync:** Loads full contact lists without caps, prioritizes saved names over carrier CNAP, includes keypad Paste/Copy/Clear, and supports optional **Firebase Sign-In/Sign-Up** + **Google / `.vcf` / `.csv` Contacts Import**.

### 🔄 Instant Updates, Architecture & Security
- **Zero-Cache In-App Direct Updater:** Resolves `/releases/latest` without 5-minute CDN delay, checks on launch & resume, downloads APK/Root `.zip` straight to `Download/` with progress %, and updates natively in KernelSU/Magisk.
- **Modular Clean Architecture:** Separated into **MVVM (`DialerViewModel` + `DialerRepository` + Jetpack `NavHost`)**, **Room Database (`GameDialerDatabase`)**, and **WorkManager (`CallLogAndRecordingSyncWorker`, `GameModeMaintenanceWorker`)**.
- **Hardened Security & Least-Privilege:** Externalized signing credentials (`keystore.properties` / env vars), `android:allowBackup="false"` with explicit XML exclusion rules, scoped `google-services.json`, minimal runtime/manifest permissions, and automated JUnit + AndroidX Test coverage ([SECURITY.md](SECURITY.md)).

---

## 📥 Installation Guide (Choose Your Version)

| Device Type | Which File to Download | How to Install |
| :--- | :--- | :--- |
| **Non-Rooted Phone** *(Normal Android)* | [`GameDialer-v3.0-release.apk`](https://github.com/delwarcracker/GameDialer/releases/download/v3.0/GameDialer-v3.0-release.apk) | Install the APK directly, open **Setup**, and set GameDialer as your **Default Phone App**. |
| **Rooted Phone** *(KernelSU / Magisk)* | [`GameDialer-v3.0-KernelSU.zip`](https://github.com/delwarcracker/GameDialer/releases/download/v3.0/GameDialer-v3.0-KernelSU.zip) | Flash the `.zip` in **KernelSU / Magisk Manager → Modules → Install**, then reboot. Future module updates appear directly in Modules! |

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

- 🚀 [**Open Latest Release (`v3.0` — Build 21)**](https://github.com/delwarcracker/GameDialer/releases/latest) — Direct APK & KernelSU `.zip` downloads + full release notes
- 🕒 [**View All Releases & Exact Timestamps**](https://github.com/delwarcracker/GameDialer/releases) — Check when each version (`v3.0`, `v2.9`, `v2.8`…) was published

---

## 👨‍💻 Creator

**Delwar Hussain** — GitHub: [@delwarcracker](https://github.com/delwarcracker)
