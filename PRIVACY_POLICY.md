# Privacy Policy — GameDialer: Play Unbroken

- **Package Name:** `com.gamedialer.app`
- **Developer:** Delwar Hussain (`askpakur@gmail.com`)
- **Effective Date:** December 29, 2026
- **Web URL:** https://delwarcracker.github.io/GameDialer/privacy.html

GameDialer is built with a local-first architecture:

1. **Local Storage:** Call logs, contacts, speed dial, quick SMS replies, custom voicemail memos, and call recordings remain on your device. Vault recordings are encrypted at rest with Android Keystore AES-256-GCM and protected by PBKDF2-HMAC-SHA256 PIN verification.
2. **Permissions:** Phone/Dialer, Call Screening, Call Log, Contacts, Microphone (only for active user-initiated recording/memos), Bluetooth audio routing, Notifications/DND, Display Over Other Apps, and optional Accessibility (foreground game detection only) are used solely to provide core calling and Dynamic Island features.
3. **Community Caller ID (Firebase):** Unknown numbers checked or reported via Community Caller ID are hashed locally with one-way SHA-256 (`numberHash`) before reaching Firebase. Community labels are shown for unknown numbers only after at least 3 unique contributors suggest a name. You can delete your community votes/suggestions anytime in **Setup → Permissions & Privacy**.
4. **Google Drive Backup:** Optional settings backups (`GameDialer-Backup.json`) are saved directly to your personal Google Drive account.
5. **Advertising & Analytics:** Google AdMob + UMP (for banner, native, and user-initiated rewarded theme ads) and Firebase Analytics/Crashlytics (no phone numbers or contacts collected; analytics opt-out available in **Setup → Permissions & Privacy**).
6. **Contact:** `askpakur@gmail.com` • https://github.com/delwarcracker/GameDialer
