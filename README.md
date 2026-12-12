<div align="center">
  <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/icon.png" alt="GameDialer Icon" width="110" height="110" />
  <h1>GameDialer</h1>
  <p><strong>Never lose a game to an incoming full-screen call again.</strong></p>
  <p>
    An iOS Liquid Glass Phone &amp; Dialer app built for gamers — incoming calls stay in a compact, draggable <strong>Floating Top Call Banner</strong> with Mute &amp; Loudspeaker controls during gameplay, and switch seamlessly to a full-featured Call Screen when you're not gaming.
  </p>
  <p>
    <a href="https://github.com/delwarcracker/GameDialer/releases/latest">
      <img src="https://img.shields.io/badge/Latest%20Release-v3.0-00D65B?style=for-the-badge" alt="Latest Release v3.0" />
    </a>
    <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-38BDF8?style=for-the-badge" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Root%20%26%20Non--Root-Supported-A855F7?style=for-the-badge" alt="Root & Non-Root" />
  </p>
  <p>
    <a href="https://github.com/delwarcracker/GameDialer/releases/download/v3.0/GameDialer-v3.0-release.apk"><strong>Download APK (Non-Root)</strong></a>
    &nbsp;•&nbsp;
    <a href="https://github.com/delwarcracker/GameDialer/releases/download/v3.0/GameDialer-v3.0-KernelSU.zip"><strong>Download Root Module (.zip for KernelSU / Magisk)</strong></a>
  </p>
</div>

---

## 🎯 Why GameDialer? (Main Purpose)

On Android, normal dialers hijack your entire screen whenever a call rings — minimizing your game, breaking controls, or causing lag in **BGMI, PUBG, Free Fire, COD Mobile, Genshin Impact, and other games**.

**GameDialer solves this:**
- **While Gaming (Game Mode ON):** Incoming & ongoing calls stay inside a sleek **Floating Top Banner** (`Answer`, `Decline/End`, `Mute`, `Speaker`, `Minimize Pill`) right above your game — **zero full-screen interruption**.
- **Auto Game Detection:** Automatically turns **Game Mode ON** the moment you launch a game, and turns it **OFF** when you exit back to your Home screen or normal apps.
- **When Not Gaming (Game Mode OFF):** Gives you a sharp, modern **Full-Screen Liquid Glass Call Screen** (`Add Call`, `Hold`, `Swap`, `Merge`, `Keypad`, `Record`, `Speaker`, `Mute`, `Quick SMS Reply`).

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
      <br /><strong>2-Way Call Recording</strong>
    </td>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/delwarcracker/GameDialer/main/screenshots/about-updater.jpg" alt="About & Direct Updater" width="210" />
      <br /><strong>In-App Direct Updater</strong>
    </td>
  </tr>
</table>

---

## ✨ Highlighted Features

- 🎮 **Game Mode Top Call Banner** — Draggable Liquid Glass floating banner & minimizable call pill with instant `Answer`, `Decline/End`, `Mute`, and `Loudspeaker` buttons. Never opens full screen while Game Mode is active.
- ⚡ **Smart Auto Game Detection** — Detects installed games (`UsageStatsManager` + real-time Accessibility monitor) and auto-toggles Game Mode ON/OFF automatically.
- 📞 **Full-Screen Dialer UI (Game Mode OFF)** — Large sharp controls supporting `Add Call`, `Hold / Resume`, `Swap`, `Merge Conference`, `DTMF Keypad`, `Record`, `Speaker`, `Mute`, and `Quick SMS Reply`.
- 🎨 **5 iOS Liquid Glass Themes** — Switch anytime between **Obsidian**, **Emerald**, **Ocean**, **Violet**, and **Crimson**.
- 🔔 **Notification Shade Banner & Native `CallStyle`** — Matching call controls in the notification shade, plus official Android 14/15 `CallStyle` & Heads-Up fallback so calls never miss or crash on **Non-Rooted** devices (iQOO, Vivo, Realme, Oppo, Xiaomi, Samsung, Pixel).
- 🎙️ **2-Way Call Recording & Built-In Player:**
  - **Root (KernelSU / Magisk):** Installs as `/system/priv-app` with `CAPTURE_AUDIO_OUTPUT` for crystal-clear internal 2-way `VOICE_CALL` recording (just like Google Dialer).
  - **Non-Root Fallback:** Supports `VOICE_RECOGNITION` / `MIC` recording with Accessibility Helper & Auto-Speaker option.
  - Listen, seek, share, or delete recordings inside the **Recordings** tab or Call History `(i)` info screen.
- 👥 **Unlimited Contacts, T9 Dialpad & Firebase Sync:**
  - Loads full contact lists (no 500-contact cap) and prioritizes **saved contact names** over carrier CNAP caller IDs.
  - Built-in number display box above the keypad with one-tap **Paste / Copy / Clear**.
  - Optional **Firebase Sign-In / Sign-Up** and **Google Account / `.vcf` / `.csv` Contacts Import**.
- 🔊 **Smart Audio & Ear Proximity:** Respects Normal / Vibrate / Silent ringer modes + DND, and turns screen OFF automatically near your ear (`PROXIMITY_SCREEN_OFF_WAKE_LOCK`).
- 🛡️ **Caller ID, Spam Scoring & Scam Protection** — Pre-seeded offline Room Caller ID database + multi-signal Spam (`0–100%`) & Scam Alert warnings (`InCallActivity`, Floating Banner, Call History, and `(i)` Detail with Block / Report Scam / Mark Safe).
- 🚫 **Automated Call Screening (`CallScreeningService`)** — Evaluates incoming calls before ringing (`Off`, `Block High-Risk Scam & Blocked`, `Silence Suspected Spam`, `Screen All Unknown Callers`).
- 📼 **Voicemail Inbox & Custom Greeting** — Manage carrier visual voicemails, custom audio/text greetings, voice notes, and 1-tap Voicemail Greeting decline.
- 🏗️ **Room + WorkManager + MVVM Navigation** — Structured local caching, reliable background maintenance workers, `allowBackup="false"`, and least-privilege permissions.
- 🔄 **Direct In-App Updates (No Chrome Needed):** Instant live release check without CDN wait, direct download into `Download/` with progress %, plus native **Update** inside **KernelSU / Magisk Manager → Modules**.

---

## 📥 Installation Guide (Choose Your Version)

| Device Type | Which File to Download | How to Install |
| :--- | :--- | :--- |
| **Non-Rooted Phone** *(Normal Android)* | [`GameDialer-v3.0-release.apk`](https://github.com/delwarcracker/GameDialer/releases/download/v3.0/GameDialer-v3.0-release.apk) | Install the APK directly, open **Setup**, and set GameDialer as your **Default Phone App**. |
| **Rooted Phone** *(KernelSU / Magisk)* | [`GameDialer-v3.0-KernelSU.zip`](https://github.com/delwarcracker/GameDialer/releases/download/v3.0/GameDialer-v3.0-KernelSU.zip) | Flash the `.zip` in **KernelSU / Magisk Manager → Modules → Install**, then reboot. Future module updates appear directly in Modules! |

### Recommended Setup Checklist (Especially Non-Root Vivo / iQOO / Xiaomi / Realme)
1. Open **Setup** tab → set **Default phone app** & allow **Phone / Contacts / Notifications**.
2. Enable **Display over other apps** (for the floating Game Mode call banner).
3. Enable **Full-screen incoming calls** (`Android 14/15`).
4. On **iQOO / Vivo / Xiaomi / Oppo / Realme**, tap **Vivo/iQOO/OEM Call Fix** in Setup and turn ON **Display in background**, **Lock screen display**, **Autostart**, and **Battery → Unrestricted**.

---

## 👨‍💻 Creator

**Delwar Hussain** — GitHub: [@delwarcracker](https://github.com/delwarcracker)
