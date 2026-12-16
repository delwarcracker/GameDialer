# GameDialer Security & Architecture Audit Baseline

## 1. Signing Credentials & Keystore Policy
- Hardcoded signing credentials have been removed from `app/build.gradle.kts`.
- Release signing now reads exclusively from environment variables (`GAMEDIALER_KEYSTORE_PATH`, `GAMEDIALER_KEYSTORE_PASSWORD`, `GAMEDIALER_KEYSTORE_ALIAS`, `GAMEDIALER_KEY_PASSWORD`) or the git-ignored `keystore.properties` file (`keystore.properties.example` provides the template).
- Never commit `*.jks`, `*.keystore`, `*.p12`, or `keystore.properties`.
- **Certificate rotation:** Run `bash scripts/rotate_keystore.sh` whenever rotating to a new signing key, then register the new SHA-1 / SHA-256 in Firebase Console (note: changing certificates requires uninstalling older-signed builds on test devices).

## 2. Firebase Configuration & API Restrictions
- GameDialer uses **only Firebase Authentication** (Email/Password + Google Credential Manager Sign-In) — Cloud Firestore, Realtime Database, and Cloud Storage SDKs are **not** bundled, so no client DB/Storage access path exists.
- **Public Repository Exclusion:** Source code and private configuration files (`app/google-services.json`, `.firebaserc`, `firebase.json`, `keystore.properties`, `*.jks`) are intentionally stripped from the public GitHub repository; only signed releases, OTA manifests (`update.json`, `module_update.json`), documentation, and media assets are published here.
- **Recommended Google Cloud Console restrictions for the Firebase Android API key:**
  1. **Application restriction:** Android apps -> package `com.gamedialer.app`, release certificate SHA-1 / SHA-256.
  2. **API restrictions:** Restrict the key strictly to **Identity Toolkit API** and **Token Service API**.
  3. **Firebase Rules:** If Firestore or Storage is ever added later, deploy explicit least-privilege rules (default deny-all unless authenticated owner) and enable Firebase App Check (Play Integrity).

## 3. Sensitive Data Backup Policy
- `android:allowBackup="false"` is enforced in `AndroidManifest.xml`.
- Explicit `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` exclude `sharedpref`, `database` (Room DB), `file`, `root`, and `external` domains from both cloud backup and device-to-device transfer.

## 4. Least-Privilege Permission Model
- Removed unused `WRITE_CALL_LOG`, `MODIFY_PHONE_STATE`, and `GET_ACCOUNTS` (`minSdk = 26`).
- `WRITE_CONTACTS` is requested on-demand only when importing a `.vcf`/`.csv` contacts file.
- `RECORD_AUDIO` is requested on-demand only when enabling Call Recording or Mic Test.
- `CAPTURE_AUDIO_OUTPUT` and `PACKAGE_USAGE_STATS` are kept strictly for privileged KernelSU 2-way `VOICE_CALL` recording and Game Mode foreground app auto-detection.
