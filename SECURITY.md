# GameDialer Security & Architecture Audit Baseline

## 1. Signing Credentials & Keystore Policy
- Hardcoded signing credentials have been removed from `app/build.gradle.kts`.
- Release signing now reads exclusively from environment variables (`GAMEDIALER_KEYSTORE_PATH`, `GAMEDIALER_KEYSTORE_PASSWORD`, `GAMEDIALER_KEYSTORE_ALIAS`, `GAMEDIALER_KEY_PASSWORD`) or the git-ignored `keystore.properties` file (`keystore.properties.example` provides the template).
- Never commit `*.jks`, `*.keystore`, `*.p12`, or `keystore.properties`.
- **Certificate rotation:** Run `bash scripts/rotate_keystore.sh` whenever rotating to a new signing key, then register the new SHA-1 / SHA-256 in Firebase Console (note: changing certificates requires uninstalling older-signed builds on test devices).

## 2. Firebase Configuration & API Restrictions
- GameDialer uses **only Firebase Authentication** (Email/Password + Google Credential Manager Sign-In) — Cloud Firestore, Realtime Database, and Cloud Storage SDKs are **not** bundled, so no client DB/Storage access path exists.
- `app/google-services.json` is scoped solely to `com.gamedialer.app` (unused `com.firelogin.app` client metadata removed).
- **Required Google Cloud Console restrictions for the Firebase Android API key:**
  1. **Application restriction:** Android apps -> package `com.gamedialer.app`, SHA-1 `09:98:08:E3:AB:27:F4:CB:89:1C:34:06:5B:9A:69:02:70:B9:09:38` (and SHA-256 `5F:E0:AB:C3:F2:C6:32:73:8B:7B:08:70:B2:BE:D8:0B:27:44:96:D3:5F:29:F2:9C:95:96:1C:C5:74:E0:A4:6D`).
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
