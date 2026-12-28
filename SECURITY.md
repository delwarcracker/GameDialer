# GameDialer Security & Architecture Audit Baseline (v3.4)

## 1. Signing Credentials & Keystore Policy
- Hardcoded signing credentials have been removed from `app/build.gradle.kts`.
- Release signing reads exclusively from environment variables (`GAMEDIALER_KEYSTORE_PATH`, `GAMEDIALER_KEYSTORE_PASSWORD`, `GAMEDIALER_KEYSTORE_ALIAS`, `GAMEDIALER_KEY_PASSWORD`) or the git-ignored `keystore.properties` file (`keystore.properties.example` provides the template).
- Never commit `*.jks`, `*.keystore`, `*.p12`, or `keystore.properties`.
- **Certificate rotation:** Run `bash scripts/rotate_keystore.sh` whenever rotating to a new signing key, then register the new SHA-1 / SHA-256 in Firebase Console.

## 2. Firebase Configuration & Community Sync Security
- **Firebase Authentication:** Supports Email/Password Sign-In/Sign-Up, mandatory Email/Google recovery binding for Recording Vault PINs, Password Reset emails, and Google Credential Manager Sign-In.
- **Cloud Firestore (`community_votes` & `number_reputations`):** Bundled `firebase-firestore` communicates under explicit least-privilege `firestore.rules` (authenticated users only, 1 vote per UID per normalized number hash, immutable vote keys/UIDs, bounded query limits, and client-side consensus gating `>= 3` independent reporters).
- **Per-User Google Drive Cloud Backup:** Backups (`GameDialer-Backup.json`) are stored inside the user's own Google Drive using least-privilege Play Services OAuth (`https://www.googleapis.com/auth/drive.file`), protected by `schemaVersion` bounds and `integritySha256` payload verification.
- **Public Repository Exclusion:** Source code and private configuration files (`app/google-services.json`, `.firebaserc`, `firebase.json`, `keystore.properties`, `*.jks`) are excluded from the public GitHub repository; only signed releases, OTA manifests (`update.json`, `module_update.json`), documentation, and media assets are published there.

## 3. Recording Vault & Sensitive Data Policy
- **Vault PIN Cryptography:** 4-digit Recording Vault PINs are hashed with salted `PBKDF2WithHmacSHA256` (`100,000` iterations, `16-byte SecureRandom` salt), verified in constant time, guarded by progressive brute-force cooldown lockout (`5+` failures -> `30s..300s`), fail-closed Firebase UID/email identity matching, and automatic session lock on app close / Recents removal.
- **Private Vault Storage:** When Vault PIN lock is active, newly recorded calls are saved into app-private `filesDir/CallVaultRecordings` rather than shared public `MediaStore` folders (and shared only on explicit user action after PIN unlock via `FileProvider`).
- **Backup & Log Privacy:** `android:allowBackup="false"` is enforced in `AndroidManifest.xml` with `backup_rules.xml` & `data_extraction_rules.xml`; `CallScreeningService` telemetry logs mask phone numbers to last 4 digits (`***XXXX`).

## 4. OTA Integrity & Least-Privilege Permissions
- **Pre-Download Fail-Closed Verification:** `AboutAndUpdateDialog` + `AppUpdateChecker` refuse OTA downloads if the remote manifest omits a SHA-256 digest and verify downloaded payloads before launching package installation over HTTPS-only redirects.
- **Permissions:** `WRITE_CALL_LOG`, `WRITE_CONTACTS`, `RECORD_AUDIO`, and `ACCESS_NOTIFICATION_POLICY` are strictly gated on explicit user actions (deleting logs, contact creation/editing/import, call recording, and Auto-DND Game Mode).
