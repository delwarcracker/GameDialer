# GameDialer Changelog

## ⚠️ IMPORTANT UPDATE — v3.8.2 (Build 33 — Dynamic Island Crash & Race Fix, KernelSU Priv-App Sync, Vivo/OEM Hardening & Play Store Sign-In Fix)
- **Fatal `BadForegroundServiceNotificationException` Dynamic Island Crash Fix (`notification_call_banner_big.xml` + `FloatingCallBannerManager` + `CallNotificationHelper`):**
  - Replaced unsupported `<View>` spacer tag in `notification_call_banner_big.xml` with `@RemoteView`-safe `<FrameLayout>`, eliminating `BadForegroundServiceNotificationException` (`InflateException: Error inflating class android.view.View`) whenever minimizing/routing a real foreground call (`ID 1001`) into Dynamic Island mode.
  - Added `Bitmap.Config.HARDWARE` software copy guard in `CallNotificationHelper.toCircularBitmap` and fixed `notif_sub_status` `layout_weight="1"` so ongoing chronometer timers are never clipped.
- **Incoming Ringing Dynamic Island, 160ms Pre-Launch Race & Heads-Up Notification Clash Fix (`FloatingCallBannerManager` + `GameDialerInCallService` + `InCallActivity`):**
  - Fixed swiping up an incoming ringing call (`Call.STATE_RINGING`) from full screen collapsing into a tiny pill without Answer/Decline controls (`computeInitialCollapseState` now keeps ringing calls expanded).
  - Tracked synchronous overlay attachment (`isBannerOverlayAttachedOrVisible`) so minimizing to Dynamic Island no longer triggers an overlapping Android `IMPORTANCE_HIGH` `CallStyle` heads-up popup right across the top of the screen, and added a `180ms` layout retry in `visibilityWatchdogRunnable` plus ongoing notification fallback updates.
  - Added `CallStateStore.isWithinAutoBannerGraceWindow()` + `InCallActivity` guard and main-thread posting in `minimizeToBanner` so stale `160ms` fallback `PendingIntent`s cannot force full-screen over a newly activated Dynamic Island.
- **KernelSU System Priv-App Module Reliability (`kernelsu-module/service.sh`):**
  - Added SHA-256 comparison (`apk_differs_from_src`) when mirroring `/system/priv-app/GameDialer/GameDialer.apk` to `/data/app/` (`UPDATED_SYSTEM_APP`), ensuring every KernelSU `.zip` flash cleanly promotes `CAPTURE_AUDIO_OUTPUT` and updates `/data/app/` even across same-`versionCode` hotfixes.
- **Vivo / OEM Startup & Dual-App Crash Fix (`GameDetectionEngine` + `PermissionHelper` + `DialerViewModel`):**
  - Wrapped `PackageManager.queryIntentActivities`, per-app `loadLabel()`, and `isGamePackage()` lookups inside safe `runCatching` guards so Vivo/OEM Dual/Cloned app profiles or malformed launcher entries never throw an uncaught `RuntimeException` during startup.
  - Guarded all `RoleManager`, `TelecomManager`, `Settings.canDrawOverlays`, and runtime permission queries in `PermissionHelper.checkPermissionsStatus()` and hardened `DialerViewModel.init` / ViewModel coroutine launches with a global `CoroutineExceptionHandler` (`safeLaunch`).
- **Duplicate Contact Row & Dynamic Island `WindowContext` Crash Guards (`ContactsScreen` + `InCallActivity` + `FloatingCallBannerManager`):**
  - Replaced duplicate-prone Compose `LazyRow` / `LazyColumn` contact keys with indexed keys (`itemsIndexed`) in `ContactsScreen` favorites and `InCallActivity` add-call sheet.
  - Unified `OverlayHost.uiContext` inside `FloatingCallBannerManager` so every `TYPE_APPLICATION_OVERLAY` view uses the active `WindowContext` consistently across Android 11–16 OEM skins (Funtouch OS / HyperOS / ColorOS).
- **Play Store Google Sign-In, Flavor Policy Isolation & Data Safety (`FirebaseAuthManager` + `DialerViewModel` + `AboutAndUpdateDialog` + `GameModeMaintenanceWorker`):**
  - Broadened Credential Manager fallback from `GetSignInWithGoogleOption` to `GetGoogleIdOption` on non-cancellation errors, restored clean `Cancelled` handling on back-press, disabled GitHub OTA checks completely when `!BuildConfig.ENABLE_SELF_UPDATE_OTA`, and hardened `deleteMyAccountAndData()` (`user_backups/{uid}` cleanup + failure guard).
- **Verification:**
  - Verified with **226/226** unit tests across `play` & `github` flavors (`113` + `113`), **0** Android Lint errors, `jarsigner` + `apksigner` signature checks, and `unzip -tq` KernelSU zip integrity.

## v3.8.1 (Build 31 — Swipe-to-Answer Fix, Zero Freeze/Blackout Loop & Android 16 Dynamic Island Fix)
- **Swipe-to-Answer Gesture Overhaul (`SwipeToAnswerDock`):**
  - Moved horizontal drag gesture tracking from the moving `.offset` thumb onto the stationary full-track container so pointer deltas never oscillate or stall mid-drag.
  - Added `Modifier.systemGestureExclusion()` on the dock pill so Android 10–16 / HyperOS right/left edge back gestures cannot intercept or cancel answer/decline swipes.
  - Tuned comfort trigger threshold (`0.54f` or `>= 0.34f` quick flick), triggered `onAnswer()` / `onDecline()` immediately upon release instead of waiting behind animations, and guaranteed auto-reset if the call state has not transitioned within `1.4s`.
- **Preview Call & `InCallActivity` Relaunch Loop / Black-Screen Freeze Fix (`BannerPreviewController` + `InCallActivity`):**
  - Fixed a critical relaunch loop where `BannerPreviewController.openFullScreenFromBanner()` re-launched `InCallActivity` on `onResume()` / `onNewIntent()`, causing main-thread UI freeze, unresponsive `End Call` / timer, black-screen focus lockouts, and suppressed Dynamic Island previews.
  - Converted `isMorphingOut` to reactive Compose state, restored `setTranslucent(false)` on resume, and ensured `LaunchedEffect(state == null)` / banner transitions always settle cleanly without leaving a black overlay task.
- **Android 11–16 Dynamic Island `WindowContext` & Fallback Watchdog (`FloatingCallBannerManager`):**
  - Switched `TYPE_APPLICATION_OVERLAY` window metrics & attachment to an explicit `createWindowContext(TYPE_APPLICATION_OVERLAY)` on Android 11–16 (HyperOS / ColorOS / Funtouch OS), and extended visibility/fallback handling to preview sessions so missing OEM pop-up window permissions never fail silently.
- **Verification:**
  - Verified with **222/222** unit tests across `github` & `play` flavors (`111` + `111`), **0** Android Lint errors, `apksigner` signature check, and signed Play API 36 `.aab` + `.apk` / GitHub APK + KernelSU `.zip` builds.

## v3.8 (Build 29 — ColorOS / OPPO A57 Dynamic Island Fix, Emergency Safeguards, Swipe Dock Redesign & Play Store Release Readiness)
- **ColorOS / OPPO & OEM Dynamic Island Vanish/Crash Fix (`FloatingCallBannerManager` + `DynamicIslandCustomViews` + `CallNotificationHelper` + `GameDialerInCallService`):**
  - Added a `320ms` overlay visibility watchdog (`visibilityWatchdogRunnable`) that detects OEM-suppressed `TYPE_APPLICATION_OVERLAY` windows (such as ColorOS background floating-window blocks) and automatically restores `InCallActivity` + keeps high-importance incoming `CallStyle` heads-up notifications active until the Dynamic Island overlay is genuinely visible on screen.
  - Eliminated hardware-bitmap crash (`Bitmap.Config.HARDWARE` software copy guard in `cropCircularBitmap`), removed overlay hardware layer pre-draw crashes & deprecated `FLAG_LAYOUT_NO_LIMITS` / `FLAG_SHOW_WHEN_LOCKED` window flags on overlays, and fixed `DynamicIslandTouchFrame` swipe-up touch interception.
  - Fixed answering calls from emergency notification fallback transitioning cleanly into the active banner/controls state.
- **Emergency Call Reliability (`GameDialerInCallService` + `InCallActivity` + `MainActivity`):**
  - Prevented emergency calls from minimizing/vanishing via Home, Back, or swipe-up gestures, and automatically re-launches full-screen UI if an emergency call ever enters banner state.
  - Added `TelephonyManager.isEmergencyNumber` / `ACTION_DIAL` bypass in `MainActivity` so emergency calls work immediately from the dialpad even without `CALL_PHONE` permission or dual-SIM picker interference.
- **Redesigned Swipe-to-Answer Dock & UI Enhancements (`SwipeToAnswerDock` + `CallDetailActivity` + `AboutAndUpdateDialog` + `SetupScreen`):**
  - Upgraded the full-screen incoming Swipe-to-Answer dock with animated directional chevrons, smooth pill track glow, and full TalkBack custom accessibility actions (`Answer` / `Decline`).
  - Added `1x` / `1.5x` / `2x` playback speed controls in `CallDetailActivity`, live Room/Contacts enrichment refresh, and Play Store flavor update checks redirecting to Google Play without in-app APK sideloading.
- **Privacy, Account Deletion & Security Hardening (`FirebaseAuthManager` + `VoicemailRepository` + `DialerViewModel` + `Room MIGRATION_4_5`):**
  - Added instant in-app **Delete My Account & Data** (`Setup → Permissions & Privacy`) along with in-app **Privacy Policy** links.
  - Encrypted custom voicemail greetings and memos at rest with unlinked `FileInputStream.fd` playback and strict audio-focus teardown; enforced multi-country international scam guards, `CancellationException` rethrow safety, and Room schema `5.json` migration.
- **Verification:**
  - Verified with **220/220** unit tests across `github` & `play` flavors, **11/11** Cloud Functions tests, instrumentation test compilation, and **0** Android Lint errors.

## v3.7 (Build 28 — Zero Full-Screen Flash, 9 Signature Themes + Rewarded Unlock, Dialpad Glitch Fix & Worldwide Spam Protection)
- **Zero Full-Screen Flash During Active Gameplay (`GameDialerCallScreeningService` + `GameDialerInCallService` + `CallNotificationHelper` + `CallStateStore`):**
  - Pre-warms foreground game detection asynchronously during `CallScreeningService.onScreenCall` so `GameModePrefs` already knows a game is active before `InCallService.onCallAdded` fires.
  - Added a `160ms` pre-launch game detection gate (`suppressFullScreenIntent`) inside `GameDialerInCallService.onCallAdded` so incoming calls while a game is open go **straight into the Dynamic Island** (`minimizeToBanner`) without ever flashing full-screen `InCallActivity` first and auto-closing.
  - Cancelled any queued full-screen retry or overlay fallback runnables whenever `minimizeToBanner` or call disconnect triggers.
- **Pitch Black Theme & 3-Rewarded-Ad 24h Gate Across All Non-Default Themes (`GameDialerTheme` + `ThemeRewardPolicy` + `GameDialerRewardedAdManager` + `SetupScreen` + `DialerViewModel`):**
  - Added **Pitch Black (`Pure True-Black`)** as the 9th signature theme while keeping **Obsidian (`Stealth AMOLED`)** as the free default theme.
  - Every non-default theme (**Pitch Black, Cyber Mint, Abyssal, Synthwave, Crimson, 24K Noir, Aurora, Solaris**) unlocks for **24 hours** after watching **3 rewarded ads** (`0/3 -> 3/3` progress per theme) and automatically switches back to **Obsidian** once 24 hours expire (with clock-rollback clamp, UMP `canRequestAds()` check, `MobileAds.initialize()` readiness wait, automatic 1-shot retry on transient `JavascriptEngine` cold-start failures, explicit ProGuard/R8 WebView JS keep rules, cancellation-safe preload TTL, and AdGuard/Private DNS error guidance).
- **Dialpad Glitch Fix (`screen-20261228-141417.mp4`), Scroll Comfort & Responsive Layout (`CallsScreen` + `DialerNavHost` + `ContactsScreen` + `RecordingsScreen` + `InCallActivity` + `ObsidianComponents`):**
  - Fixed system Gboard popup when tapping dialpad input (`InterceptPlatformTextInput` + IME hide/focus clear) and eliminated the bottom list peek-through slit (`bottomDockHeightDp` flush dock + measured `dialpadSheetHeightPx`).
  - Removed `ObsidianPrimaryButton` inner `.fillMaxWidth()` row-crush bug across 6 screens, cached `SignatureBackdrop` / `ObsidianCard` gradient brushes, converted `VoicemailManagementSection` to lazy `LazyListScope` items, added atomic `ContactsScreen` section/A–Z rail bounds, fixed paused playback completion in `CallDetailActivity`, and made `InCallActivity` split-screen/landscape responsive.
- **Worldwide Support & Global Spam Protection (`SpamProtectionEngine` + `ScamPatternAnalyzer` + `CallerIdRepository` + `ProtectionAndVoicemailUi` + `GameDialerBackupManager`):**
  - Auto-detects SIM/Network/Locale ISO across 55+ countries, isolates India-specific `TRAI 140/160` & India shortcodes from non-`IN` regions, adds global emergency shortcodes (`112`, `911`, `999`, `000`, `110`, `119`) & toll-free/premium-rate rules, adds region selector chips in **Spam Protection**, expands global scam keywords, syncs `preferredCountryIso` in Drive backup, and adapts WhatsApp/Telegram shortcuts.
- **Privacy-Safe Google / Firebase Analytics (`GameDialerAnalytics`) & Verification:**
  - Added privacy-safe aggregate Country/Region, screen view, flavor, and theme unlock analytics (zero phone numbers or PII logged).
  - Verified with **105/105** unit tests per flavor (`github` + `play`), **11/11** Cloud Functions tests, AndroidTest compilation, and **0** Android Lint errors.

## v3.6 (Build 27 — Cross-Device GPU Scroll Fix, Universal Root `priv-app` Activation & Responsiveness)
- **GPU Scroll Ghosting & Rendering Glitch Fix (`ObsidianCard` + `DialerNavHost` + `SetupScreen`):**
  - Removed transparent `Surface` (`color = Color.Transparent` + `shadowElevation > 0`) offscreen shadow layers that caused blank areas, double-drawn rows, and text ghosting during fast scroll on MediaTek Mali / Qualcomm Adreno GPUs across Android 14–16 devices.
  - Split **Setup → Permissions & Privacy** into clean modular cards (**Permissions List** + **Device & Privacy Controls**) with `108dp` bottom nav clearance so every screen size scrolls smoothly without overlapping controls.
- **Universal Root `priv-app` Activation Fix (`kernelsu-module/`):**
  - **`customize.sh`:** Detects KernelSU v1.0+ missing metamodule warnings, automatically removes conflicting pre-existing non-system `/data/app` installs (`pm uninstall`) so `/system/priv-app` activates cleanly on first reboot (while preserving data if already privileged).
  - **`service.sh` + `post-fs-data.sh`:** Detects blocked priv-app promotions after boot (`SYS_APK_MOUNTED=1` without `PRIVILEGED`) and cleanly resets `/data/system/package_cache/*`, mirrors the APK into `/data/app` **only** when `PRIVILEGED` is verified (preventing KernelSU module unmount crashes without overriding a pending priv-app scan), and auto-grants `GET_USAGE_STATS`, `SYSTEM_ALERT_WINDOW`, `USE_FULL_SCREEN_INTENT`, `TURN_SCREEN_ON`, and `ACCESS_RESTRICTED_SETTINGS`.

## v3.5 (Build 26 — 8 Signature Themes, Incoming Call/Ringtone Fix, KernelSU Priv-App Fix & Deep Security Hardening)
- **Normal-Mode Incoming Call & Ringtone Reliability Fix (`CallRingerManager` + `GameDialerInCallService` + `InCallCallUiLauncher` + `FirstTimeSetupScreen`):**
  - Prioritizes `PendingIntent` with `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` on Android 14–16 so Xiaomi HyperOS / MIUI never silently drops `InCallActivity`, extends wake-lock startup reliability, promotes **Full-Screen Incoming Calls (`USE_FULL_SCREEN_INTENT`)** directly into the required onboarding checklist, and adds an unlocked overlay fallback so incoming calls are never invisible or unresponsive.
  - Upgraded incoming ringtone playback with in-process looping `MediaPlayer` + `OnCompletionListener` restart, 1600ms async-prepare timeout fallback to system `Ringtone`, orphan player leak cleanup, immunity from transient telecom/BT `AUDIOFOCUS_LOSS`, and mid-ring `RINGER_MODE_NORMAL` recovery.
- **KernelSU / Magisk Root Module `priv-app` Fix (`kernelsu-module/`):**
  - Added `com.android.voicemail.permission.READ_VOICEMAIL` to `privapp-permissions-com.gamedialer.app.xml` so enforcing Android 9–15 ROMs never reject priv-app grants.
  - Moved `/data/system/package_cache/*` cleanup safely into `post-fs-data.sh` (with `u:object_r:system_file:s0` SELinux context restoration), removed invalid `pm grant CAPTURE_AUDIO_OUTPUT` & boot `pm install` loops from `service.sh`, and automatically granted `GET_USAGE_STATS`, `SYSTEM_ALERT_WINDOW`, `USE_FULL_SCREEN_INTENT`, `TURN_SCREEN_ON`, and `ACCESS_RESTRICTED_SETTINGS`.
- **8 Signature Themes & Atmospheric Glass UI (`GameDialerTheme` + `ObsidianComponents` + `SetupScreen` + `InCallActivity` + `FloatingCallBannerManager`):**
  - Expanded from 5 to **8 curated themes** (**Obsidian**, **Emerald**, **Ocean**, **Violet**, **Crimson**, **Gold Noir**, **Aurora**, **Solar Flare**) with `SignatureBackdrop` ambient glow, 2-tone card depth gradients, luminous top highlights, luminance-safe `contrastContentColor()`, floating capsule dock, and an interactive mini-phone preview gallery in **Setup**.
- **AES-256-GCM Recording Vault, Community API & Firestore Hardening:**
  - Encrypted locked recordings with hardware/Android Keystore **AES-256-GCM** in `RecordingVaultCrypto` (with safe Share cache preservation across Android share-sheet lifecycle).
  - Enforced server-side SHA-256 hash & key matching in Cloud Functions (`functions/validation.js`), removed raw phone numbers from public community feeds, blocked single-vote `SAFE` trust bypasses (`isVerifiedSafe = false`), preserved local `"User Tagged"` names over negative feedback flags, fixed `scheduleBackgroundEnrichment` contact/community race condition, and eliminated main-thread `UsageStats` stalls in `GameModePrefs.shouldUseBannerOnlyFast()`.
- **Android Auto & Wear OS Call Controls (`CompanionSyncCoordinator` + `CallNotificationHelper` + `CallActionReceiver`):**
  - Native `CallStyle` incoming/ongoing call controls (`Answer`, `Decline`, `Mute`, `Audio Route`, `End`), Call Waiting & Game Mode wearable actions, missed-call callbacks & quick voice replies, caller context tags (`Work` / `Delivery` / `Scam Warning`), and Google Assistant voice call-back routing.
- **Play Flavor Isolation & Verification Quality:**
  - Isolated `CAPTURE_AUDIO_OUTPUT`, `REQUEST_INSTALL_PACKAGES`, OTA self-updater, and KernelSU paths strictly to the `github` flavor (`play` flavor verified clean), updated `.github/workflows/android-ci.yml` for flavor-specific outputs, and verified **102/102** unit tests per flavor (`github` + `play`), **11/11** Cloud Functions tests, and **0** Android Lint errors.

## v3.4 (Build 25 — First-Time Permissions Setup, 3-User Name Suggestions, AdMob Integration & 4-Round Bug-Clean Hardening)
- **First-Time Permissions Setup & Sideload Restricted Settings Guide (`FirstTimeSetupScreen` + `GameModePrefs` + `DialerViewModel`):**
  - Fresh installs automatically launch the **Welcome to GameDialer** onboarding screen displaying live `X/4 Core` permission readiness and 1-tap prompts for **Default Phone App (`ROLE_DIALER`)**, **Phone / Call Log / Contacts / Notifications**, **Display Over Other Apps**, **Caller ID & Spam Screening (`ROLE_CALL_SCREENING`)**, **Usage Access (Auto Game Mode)**, **Lock-Screen Full-Screen Calls**, and **Call Recording Microphone**.
  - Includes a built-in **Sideload APK: Allow Restricted Settings** card with step-by-step instructions (`App Info -> ⋮ -> Allow restricted settings`) and a direct **Open App Info** shortcut for Android 13–16 sideloaded installs.
- **Google AdMob Monetization (`GameDialerAds` + `ad_native_obsidian_card.xml`):**
  - Integrated Google Mobile Ads SDK (`23.6.0`) with UMP consent support (`UserMessagingPlatform`) and background initialization so call/startup performance stays fast.
  - Added theme-matched **Obsidian Native Ads** (`PostCallSummarySheet`, inline `CallsScreen`, inline `ContactsScreen`) and **Adaptive Banner Ads** (`CallDetailActivity`, `SetupScreen`, `RecordingsScreen`) using Google Test IDs in `debug` and production Ad Unit IDs in `release`.
  - Strict safety policy hides/pauses all Ads during `Game Mode ON`, never loads ads in `InCallActivity`, `FloatingCallBannerManager`, `FirstTimeSetupScreen`, or `RecordingVaultGate`, and collapses unfilled containers to `0dp`.
- **Play-Store Compliant Name Suggestion Card & Live Community Caller Identification (`PostCallSummarySheet` + `CallDetailActivity` + `FirestoreCommunitySyncClient` + `CallerIdRepository` + `GameDialerInCallService`):**
  - Added a Truecaller-style **Name Suggestion Card** in `PostCallSummarySheet` (excluding saved contacts, auto-prefilling lookup names for 1-click Suggest, requiring `>= 3` unique UIDs before public display) and full-width Suggest/Save Private controls in `CallDetailActivity`.
  - Fixed critical bug where 3+ positive community name votes set `reportCount >= 3` and could trigger high-risk auto-blocking; ensured spam votes never count toward positive name consensus and community-promoted names keep `isVerifiedSafe = false`.
  - Enforced strict UGC validation (`NameSuggestionValidator` & `firestore.rules`), query limit enforcement (`request.query.limit != null`), non-blocking SHA-256 `numberHash` community lookup (`1200ms` timeout), `"Wrong name?"` reporting, **Delete My Community Votes**, and **Unlist / Hide Number** privacy controls.
  - Upgraded Room schema cleanly (`v3 -> v4`, non-destructive `MIGRATION_3_4` adding `suggestedName`).
- **In-Call Dynamic Island & UI Bug Fixes:**
  - Fixed `FloatingCallBannerManager` inverted collapse state when `morphFromFullScreen = true` so minimizing cleanly shrinks to the punch-hole capsule pill, enabled circular bitmap caching (`lastRawPhotoRef`), replaced per-frame `Path()` allocations with `RectF`, fixed diagonal drag guards & unique `LazyColumn` keys in `InCallActivity`, removed the external community sync URL field in favor of native Firebase Cloud Firestore, and updated the green `#25D366` WhatsApp vector logo.
- **In-Call Add-Call Keypad Clipping Fix (`InCallActivity` -> `InCallAddCallSheet`):**
  - Fixed the issue shown in screen recordings where typing digits with T9 matches pushed `*, 0, #`, `Clear`, and `Call` off the bottom of the **Add Another Call** sheet (`rememberModalBottomSheetState(skipPartiallyExpanded = true)`, scrollable bounded `96dp` T9 results strip, `navigationBarsPadding()` + `imePadding()` + `verticalScroll`).
- **Vault Security & Audio Privacy Hardening (`GameModePrefs` + `RecordingVaultGate` + `CallRecorderManager` + `AboutAndUpdateDialog`):**
  - Upgraded 4-digit Vault PIN hashing from single SHA-256 to random-salted **PBKDF2WithHmacSHA256** (`100,000` iterations, constant-time verify, seamless legacy v1 hash auto-upgrade) + progressive wrong-attempt cooldown (`5+` failures -> `30s..300s`).
  - Enforced **fail-closed Firebase UID identity matching** on Vault recovery, plus app-private recording vault storage (`filesDir/CallVaultRecordings` with `FileProvider` share support) when Vault PIN lock is enabled so media/file managers cannot play locked recordings without PIN.
  - Added pre-download **SHA-256 manifest enforcement** in `AboutAndUpdateDialog` (blocks unsigned OTA downloads before wasting data), SHA-256 integrity checks + `communityReportExpiryDays` restoration + removal of 400-entry backup cap in `GameDialerBackupManager`, and phone-number masking in CallScreening logs.
- **Spam, Call Screening & Firestore Community Sync Fixes:**
  - Removed slow full-table device contact scan on `CallScreeningService`'s 3.5s critical path (`ContactPhotoHelper`), moved CallScreening telemetry writes to an app-lifetime scope so service unbind doesn't cancel logs, handled Private/Hidden callers under `SCREEN_UNKNOWN` + STIR/SHAKEN checks, fixed `CommunitySpamEvaluator` false-positive precedence bug (`fpPenalty`), fixed `EXACT` > `PREFIX` allow/block rule precedence, and fixed Firestore community consensus threshold (`>= 3`) + HTTPS push-ack sync recovery.
- **Telecom, Game Mode, Dynamic Island & Ringer Reliability Fixes:**
  - Invoked `startCallForeground` at call start (preventing silent background mic recordings on Android 14+), tracked initial mute state safely, respected DND Priority Contacts/Starred/Repeat Callers in `CallRingerManager`, added `configChanges` on `InCallActivity`, guarded `minimizeToBanner` when overlay permission is missing, added `ACCESS_NOTIFICATION_POLICY` + Setup **Auto-DND in Games** toggle, added OEM game booster sidebars to ignored overlays so Game Mode doesn't turn OFF mid-match, and ran `GameModeTileService` sync off main thread.
- **Database, Backup & Community Sync Reliability Fixes (`GameDialerDatabase` + `GameDialerBackupManager` + `GoogleDriveBackupClient` + `DialerRepository`):**
  - Fixed fresh-install `seedCallerIdEntries` populating all 24 columns so official helplines seed cleanly without `SQLiteConstraintException`.
  - Fixed `PendingDriveRestore` rotation state loss (`rememberSaveable`), added canonical key-sorted JSON `integritySha256`, added full `CallerIdEntity` v3 backup/restore fields, persisted `communityReportExpiryDays` in `GameModePrefs`, allowed non-Google Firebase Email users to select any Google account for Drive backup, cleared stale Room cache on empty contacts list, and targeted single `Data._ID` rows on multi-number contact edits.
- **UI/UX, Seekbar, Overlap & Accessibility Polish:**
  - Fixed closed-dialpad `CallsScreen` bottom padding (`156dp`) and open-dialpad bottom clearance (`468dp`), switched tab/Auth fields to `rememberSaveable`, moved `dialIntentNonce` to a 1-shot navigation trigger, fixed `CallDetailActivity` `MediaPlayer` job race & disabled inactive seekbars, refreshed `hasDndPolicyAccess` cleanly on resume, guarded duplicate contact merge with a confirmation dialog, fixed `PostCallSummarySheet` contact/photo forwarding, added TalkBack actions to `SwipeToAnswerDock`, and moved duplicate-contact scan off the composition thread.

## v3.3 (Build 24 — Live Firebase Community Sync, Google Drive Backup & Vault Security Upgrades)
> **Notice:** **This week's last update.** Thank you for testing and all the feedback!

- **Lock-Screen Full-Screen Incoming Call Fix (`GameModePrefs` + `GameDialerInCallService` + `InCallActivity`):**
  - Locked or screen-off phones now reliably wake via `SCREEN_BRIGHT_WAKE_LOCK | ACQUIRE_CAUSES_WAKEUP` and launch `InCallActivity` directly over Keyguard (`isScreenLockedOrOff`), even on Android 14–16 when full-screen intent is restricted — while reserving the Floating Call Banner strictly for unlocked active gaming / Game Mode.
- **Live Firebase Cloud Firestore Community Spam Database (`FirestoreCommunitySyncClient` + `firestore.rules`):**
  - **Live Spark-Plan Community Spam Database (`community_votes`):** Authenticated users automatically publish spam/scam reports and sync verified multi-reporter consensus reports via Cloud Firestore (`firelogin-app-20261209`) with strict 1-vote-per-UID-per-number `firestore.rules` protection and offline-first Room caching (plus ready-to-deploy `functions/` & `storage.rules` templates for future Blaze upgrades).
- **Per-User Google Drive Cloud Backup & Local JSON Export/Import (`GoogleDriveBackupClient` + `GameDialerBackupManager`):**
  - Back up and restore Spam Rules, Caller-ID tags, Speed Dial slots, Quick SMS templates, and dialer preferences directly to your own **Google Drive (`GameDialer-Backup.json`)** using Play Services OAuth (`drive.file` scope — zero Firebase storage cost), alongside portable Local JSON Export/Import (**Setup → Appearance**).
- **Recording Vault PIN Lock Across Recordings & Call History (`RecordingVaultGate` + `CallDetailActivity` + `RecordingsScreen` + `GameModePrefs`):**
  - Call History rows, exact timestamps, call durations, and inline call recordings remain visible for fast reference, while tapping **Play, Seek, Share, or Delete** requires unlocking your 4-digit `SHA-256` hashed Vault PIN **once per app session** (automatically relocking whenever the app closes or is swiped away from Recents).
- **Mandatory Firebase Account Binding, Forgot PIN Email Recovery & Setup Security Confirmation (`VaultPinSetupDialog` + `VaultPinRecoveryDialog`):**
  - Setting a Recording Vault PIN requires signing in with your Email / Google Firebase account for recovery (`vaultRecoveryEmail` / `vaultRecoveryUid`).
  - Forgot-PIN recovery supports re-verifying via **Email & Password**, **Google Sign-In**, or **Send Reset Email** directly from the unlock prompt.
  - Setup PIN management strictly enforces **Current PIN verification**, **Confirm PIN matching**, and a **2-step Remove Confirmation** so nobody can bypass or reset your lock from Settings.
- **Swipe-to-Answer / Decline & Post-Call Summary Sheet (`SwipeToAnswerDock` + `PostCallSummarySheet` + `CallStateStore`):**
  - Optional pocket-safe horizontal slide-to-answer/decline dock (**Setup → Game Mode → Swipe to Answer Calls**) alongside large Answer/Decline buttons.
  - Shows Call Duration, Spam Risk Badge, and 1-tap **Call Back**, **Details / Save**, **WhatsApp**, **Report Spam / Mark Safe**, and **Listen Recording** actions when a call ends while unlocked.
- **Pro Audio Player, Compact Duplicate Contact Merger, Social Shortcuts & Dynamic Island Theme Sync:**
  - Upgraded Recordings tab with real-time **Search Bar**, interactive **Seekbar Slider** + live duration timer, and **`1x / 1.5x / 2x` Speed Toggle**.
  - Compact `92%`-width **Clean Duplicates** dialog (`DuplicateContactsFinder` + `DuplicateContactsDialog`) with crisp `Merge (N)` controls and prominent phone numbers, **WhatsApp & Telegram** shortcuts inside **`(i)` Call Detail**, and Dynamic Island accent/background theme sync across all 5 Obsidian themes (`bannerPaletteForTheme`).
- **Verification Quality:**
  - Verified with **70/70** passing unit tests across `14` test suites, **0** Android Lint errors, and v2 APK signature verification (`apksigner verify`).

## v3.2 (Build 23 — Truecaller-Grade Spam & Scam Protection Upgrade)
- **Production-Grade Spam & Scam Detection Engine (`SpamProtectionEngine` + `ScamPatternAnalyzer` + `PhoneProtectionModels`):**
  - **Dual Score + Confidence Model (`0–100`):** Emits independent `spamScore` and `confidenceScore` alongside categorized `scamCategory`, `reputationHistory`, and human-readable `detectionSignals` displayed in `(i) Call Detail`, Incoming Full-Screen, Top Banner, and Call History.
  - **Fraud & Semantic Detection (`ScamPatternAnalyzer`):** Detects **Fake KYC / Identity Fraud**, **Banking / OTP Phishing**, **Government / Authority Impersonation**, **Financial / Prize Fraud**, low-entropy/sequential spoofed CLI numbers, and suspicious international prefixes (`+216`, `+222`, `+375`, `+881`, `+882`, etc.).
  - **Robocall, Time & Frequency Analysis (`CallPatternSignals`):** Tracks 30-minute call bursts, 24-hour flood frequency, repeated missed streaks, and `00:00–05:30` odd-hour bursts while damping risk for numbers previously answered cleanly.
- **Offline-First Community Intelligence & Configurable HTTPS Sync (`CommunitySpamEvaluator` + `CommunitySpamApiClient` + `CallLogAndRecordingSyncWorker`):**
  - **Multi-Reporter Consensus & Anti-Spam Safeguards:** Requires independent multi-reporter agreement (`>= 3` unique `reporterHash` voters or verified consensus) before auto-elevating confidence; prevents duplicate votes via unique DB index `(normalizedKey, reporterHash)` and local submission throttling.
  - **Decay & Auto-Expiry:** Applies a 30-day 50% time-decay window and automatically prunes expired (`> 90` day) reports via `CallLogAndRecordingSyncWorker`.
  - **Zero-Network Critical Path & Secure Optional Sync:** Keeps `CallScreeningService` 100% local Room DB with `0` network calls inside a `3,500ms` deadline + atomic `respondOnce` guard. Optional user-configured HTTPS backend (`ProtectionConfig.communitySyncEndpointUrl`) enforces TLS (`https://`), Firebase ID token bearer auth, sliding-window rate limits, and `429` backoff — with no hardcoded endpoints or secrets (`docs/SPAM_PROTECTION_ARCHITECTURE.md`).
- **Four Protection Modes & False-Positive Prevention (`ProtectionPolicyEvaluator` + `ProtectionConfig`):**
  - Updated **4 Modes**: **Allow All** (`OFF`), **Warning Only** (`BLOCK_HIGH_RISK`), **Smart Blocking** (`SILENCE_SUSPECTED_SPAM`), and **Maximum Protection** (`SCREEN_UNKNOWN`) with configurable auto-block thresholds, block-international-unknowns toggle, and live screening telemetry counters (**Screened**, **Blocked**, **Silenced**, **Warned**).
  - **Strict False-Positive Shield:** Never classifies unknown callers or legitimate international numbers (`+1`, `+44`, `+971`, etc.) as spam without concrete risk signals; protects saved contacts and whitelists unless manually blacklisted (manual block takes highest priority); shields verified businesses, TRAI `160` banking/transactional callers, hospitals, deliveries, and official helplines (`112`, `1930`, etc.); supports 1-tap **Not Spam / Safe** false-positive correction learning and **Exact / Prefix** Whitelist & Blacklist rules in `ProtectionManagerSheet`.
- **Room Database v3 Safe Migration (`GameDialerDatabase`):**
  - Non-destructive `MIGRATION_2_3` preserves all existing call history, contacts cache, voicemails, recordings, and Caller ID entries while extending `caller_id_entries` and adding `community_spam_reports`, `protection_rules`, and `spam_protection_stats` (verified with schema export `3.json`, unit migration tests, and 20-coroutine concurrent DAO tests).
- **Group Call / Conversation Mode & Multi-Call Merge Fix (2, 3, 4+ Callers):**
  - **Real VoLTE / IMS + GSM Merge Support (`ConferenceCallLogic` + `GameDialerInCallService`):** Fixed missing Merge button when Android VoLTE/IMS uses `conferenceableCalls` or omits `CAPABILITY_MERGE_CONFERENCE`, added `onParentChanged` & `onConferenceableCallsChanged` callbacks, filtered child conference calls (`parent != null`) out of top-level call slots, fixed merging **3rd & 4th callers** onto an active/held Group Conference (`mergeConference()` + `conference()` fallback), and properly labeled held conferences as `Group Call (N)`.
  - **Group Conversation Mode UI (`InCallActivity` + `FloatingCallBannerManager` + `BannerPreviewController`):** Prominent `READY TO MERGE` banner with side-by-side **Swap** & **Merge Calls / Merge to Group** controls, live **GROUP CONVERSATION • N CALLERS** participant chips card, dedicated **Manage / Split (1-on-1)** & **+ Add Caller** buttons, updated **Group Conversation** management sheet, Dynamic Island `GROUP N` status pill, and multi-caller group support in Preview mode.
- **Polished Full-Screen Incoming & Active Call UI (`InCallActivity`):**
  - Redesigned tactile glass control dock with larger **88dp** Answer / Decline buttons, **74dp** 3x2 grid action buttons, **62dp** End Call pill, **124dp** caller avatar with animated pulsing halo, gradient ambient backdrop, caller metadata status pills, and guarded swipe-up minimize-to-Dynamic-Island gesture (triggers only at scroll boundary).
- **Telecom, Recording & Notification Stability:**
  - **Reliable Full-Screen Expand Fallback (`FloatingCallBannerManager`):** Uses `PendingIntent` + Android 14+ `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` when expanding from Dynamic Island or when overlay attachment fails.
  - **Call State & Audio Routing Reliability (`GameDialerInCallService` + `CallStateStore`):** Added async recording race guard across stop/disconnect, reverted optimistic audio route on Telecom `OutcomeReceiver.onError`, demoted microphone FGS type when recording stops, gated auto-speaker to incoming ring transitions, hid Mute/Speaker notification buttons during ringing, and prevented `BannerPreviewController` from hijacking active calls or running `MediaRecorder` I/O on the main thread.
  - **Cold-Start SIM Picker & Photo Safety (`MainActivity`, `ContactPhotoHelper`, `CallRecorderManager`):** Fixed empty `SimAccountInfo` state on cold start and added bounded `inSampleSize` BLOB photo decoding + safe `MediaRecorder.release()` cleanup.
- **Data, Voicemail, Game Mode & UI Hardening:**
  - **Contacts & CallLog Sync (`DialerRepository`):** Syncs Room cache accurately even when device contacts/call log are cleared (`querySucceeded`), resolves numeric `SubscriptionManager` IDs for SIM save locations, and updates only the target `Phone` row (`Data._ID`) on multi-number contact edits.
  - **Voicemail Custom Greeting Controls (`VoicemailRepository`, `ProtectionAndVoicemailUi`, `DialerViewModel`):** Prunes deleted system voicemails safely and adds **Play / Stop / Delete** controls for custom recorded voicemail greetings.
  - **Game Mode & OTA Integrity (`GameModePrefs`, `AppUpdateChecker`, `service.sh`):** Added `didOwnAppForegroundAfterExit()` guard with IME exclusion, prevented OTA downgrade on KernelSU reboot (`-ge` version check), enforced HTTPS redirects and strict release URL checks on `/releases/latest` fallback.
  - **Compose Screens, Lint & Tests:** Fixed ViewModel reload/playback race guards (`AtomicInteger` generations), `CallsScreen` swipe state & duration display, `ContactsScreen` empty-state flicker + scrollable A–Z rail, `RecordingsScreen` non-destructive refresh, `SetupScreen` `BackHandler` + searchable full app list, Contact delete confirmation dialog, `0` Android Lint errors, and expanded unit/UI tests (**47/47** passing).

## v3.1 (Build 22)
- **Obsidian Gaming UI Redesign & Modular Screens (`DialerNavHost` + `ObsidianComponents`):** Complete Obsidian design system across **Calls**, **Contacts**, **Recordings**, and **Setup** with fast `120ms` tab transitions, categorized Setup sections (`Appearance`, `Game Mode`, `Call Recording`, `Permissions & Privacy`, `Spam Protection`, `About & Updates`), compact `About` trigger pill, segmented Call History filter chips (`All`, `Missed`, `Incoming`, `Outgoing`, `Spam`), swipe-to-call / swipe-to-delete history actions, and redesigned **Auth & Sync**, **Protection Manager**, and **`(i)` Call Detail** screens.
- **Punch-Hole Dynamic Island (Portrait & Landscape Top-Center):**
  - Wraps compact call pill cleanly around the camera cutout in **Portrait** and stays anchored **Top-Center** (`Gravity.TOP or Gravity.CENTER_HORIZONTAL`) in **Landscape** with automatic geometry updates on screen rotation and zero status-bar overlap.
  - Smooth shrink-to-island morph animation when swiping up or pressing Home/Back from Full-Screen Call UI, live `~30fps` waveform visualizer, single-tap expand/collapse pill, call-waiting (`Decline` / `Hold & Answer`) + multi-call (`Swap` / `Merge`) controls directly inside the Dynamic Island.
- **Full-Screen Call UI, Dual-SIM & Conference Upgrade (`InCallActivity` + `SimAccountHelper`):**
  - Dual-SIM support (`SimPickerDialog`, per-number/preferred SIM resolution, SIM badges in history & add-call), Speed Dial (`2`–`9`) & long-press `1` Voicemail dialing, conference participant split/disconnect controls, contact-backed **Add Another Call** sheet (with photos, Favorites chip, and T9 keypad search), custom Quick-Reply SMS templates, and background missed-call notifications with `Call Back` / `Message`.
- **T9 Search, Contacts Save Account Picker & Inline Call History Recordings:**
  - Fixed T9 dialpad search filtering and persisted T9 results smoothly even when collapsing/expanding the dialpad sheet.
  - Added account/storage location selector when creating contacts (**Google**, **SIM Card**, or **Device / Phone** storage).
  - Merged call recordings inline directly beneath their matching call entry inside the **`(i)` Call Information** chronological timeline (`matchesCallFields`), plus `FileProvider`-backed recording sharing and delete support.
- **Auto Game Mode Engine Reliability (`GameModePrefs` + `GameModeTileService`):**
  - Hardened foreground game auto-detection, exit restoration, system app exclusions, screen lock/unlock, reboot/process-death state recovery, missing Usage Access handling, and stale `UsageStats` filtering so Game Mode toggles accurately only when games open/close.
- **Database, Security & Concurrency Hardening:**
  - **Safe Room Migrations (`GameDialerDatabase`):** Removed destructive fallback in production, added versioned migrations + startup integrity verification preserving all call history, Caller ID/spam rules, voicemail records, and recording metadata across updates.
  - **Call Screening Deadline & Exactly-Once Guard (`GameDialerCallScreeningService`):** Added coroutine deadline + atomic once-guard + exception-safe fallback so `respondToCall()` responds reliably before background DB logging completes.
  - **Recording & Caller ID Safety (`CallRecorderManager`, `DialerRepository`, `SpamProtectionEngine`, `AppUpdateChecker`):** Protected against MediaStore `openOutputStream` failures before deleting temp recordings, preserved cached recording metadata when MediaStore queries fail, enforced explicit allowlist state (`Mark Safe` vs `Unblock`), and added OTA **SHA-256 checksum verification** for downloaded APK & KernelSU ZIP packages.
- **Public Release Hygiene:** Removed source code, Firebase config (`google-services.json`), and signing credentials from the public GitHub repository; repository hosts public releases, changelogs, and OTA manifests (`update.json` / `module_update.json`).

## v3.0 (Build 21)
- **Caller ID Database & Spam/Scam Protection Engine (`SpamProtectionEngine` + Room `CallerIdEntity`):** Pre-seeded Room database + offline multi-signal scoring (`0–100%`) identifying telemarketers (TRAI `140`/`160`), helplines (`1930`, `112`), STD/country regions, suspicious international prefixes, and robocall bursts, with live Scam/Spam badges across Incoming Full-Screen, Top Banner, Notifications, Call History, and `(i)` Detail screen (plus custom Caller ID tagging, Block, Report Scam, and Mark Safe).
- **Automated Call Screening (`GameDialerCallScreeningService`):** Evaluates incoming calls before ringing (`Off`, `Block High-Risk Scam & Blocked`, `Silence Suspected Spam`, `Screen All Unknown Callers`) and logs screening verdicts into Room.
- **Voicemail Inbox & Custom Greeting (`VoicemailRepository`):** Carrier visual voicemail sync, custom audio/text greeting recorder, voice note inbox (Play/Stop/Mark Read/Delete), and 1-tap Voicemail Greeting decline inside `InCallActivity`.
- **Architecture & Background Reliability:** Refactored `MainActivity` (`1,106` → `283` lines) into MVVM (`DialerViewModel` + `DialerRepository` + `PermissionHelper` + Jetpack `NavHost`), backed by Room (`GameDialerDatabase`) and `WorkManager` periodic/on-demand sync (`CallLogAndRecordingSyncWorker`, `GameModeMaintenanceWorker`).
- **Security, Backup & Least-Privilege Permissions:** Externalized signing credentials (`keystore.properties` / env vars) + rotated keystore password, enforced `android:allowBackup="false"` with explicit XML exclusion rules, scoped `google-services.json` + documented API restrictions (`SECURITY.md`), removed unused `WRITE_CALL_LOG` / `MODIFY_PHONE_STATE` / `GET_ACCOUNTS` / `MANAGE_OWN_CALLS` permissions, and added unit + instrumented test suites.

## v2.9 (Build 20)
- **Universal Contact Photo Fix (`ContactPhotoHelper`):** Loads saved contact photos reliably via `PHOTO_URI`, `PHOTO_THUMBNAIL_URI`, `openContactPhotoInputStream`, and `ContactsContract.Data` BLOB fallback — now shown across **Call History**, **Contacts**, **T9 Dialpad**, **Incoming Full-Screen**, **Floating Banner**, **Notifications**, and **`(i)` Call Information**.
- **Exact Timestamps & Talk Durations in Call History:** Every grouped row in `Calls` now clearly displays the exact call clock time (`hh:mm a` / date), relative time, and talk duration (`1m 24s`, `45s`).
- **Full Per-Contact Call History in `(i)` Screen:** Tapping `(i)` opens the complete chronological call log for that number with every call's type (`Incoming` / `Outgoing` / `Missed` / `Rejected`), exact timestamp, talk duration pill, and total call summary alongside Call Recordings.
- **Instant In-App Update Detection:** Bypasses `raw.githubusercontent.com`'s 5-minute CDN cache via live `/releases/latest` tag + GitHub API lookup with `useCaches = false`, `Cache-Control: no-cache`, and automatic `ON_RESUME` update re-checks.

## v2.8 (Build 19)
- **Incoming Call Contact Photo (Full-Screen & Banner):** Displays saved contact photo inside the ring-bordered avatar circle on Full-Screen calls, as a small circular avatar on the left of the Game Mode Floating Banner, and in incoming CallStyle notifications.
- **Grouped Call History with Count `(N)`:** Multiple calls from the same number now combine into a single clean row with the repeat count in brackets next to the caller name/number (e.g., `Home Minister (5)`).
- **Silence Incoming Call via Volume or Power Button:** Pressing Volume Up, Volume Down, or the Power button during an incoming call immediately silences both ringtone and vibration across Ring, Vibrate, and Silent modes (`InCallService.onSilenceRinger()`, `InCallActivity.dispatchKeyEvent()`, plus `VOLUME_CHANGED` / `SCREEN_OFF` listeners).

## v2.7 (Build 18)
- **Non-Root Call Recording Crash Fix (iQOO 9 / Vivo / Android 14–15):** Skipped unnecessary `startForeground(PHONE_CALL | MICROPHONE)` promotion on non-rooted devices (`!hasCaptureAudioOutput`), skipped restricted `VOICE_CALL` source on non-rooted devices, and guarded `MediaRecorder(useContext)` creation cleanly inside `try/catch(Throwable)`.
- **Rooted Devices Preserved 100%:** Rooted KernelSU/Magisk priv-app installations continue using privileged `startForeground` + `VOICE_CALL` internal 2-way recording unchanged.

## v2.6 (Build 17)
- **Non-Root APK (`GameDialer-v2.6-release.apk`) vs Root ZIP (`GameDialer-v2.6-KernelSU.zip`):** Clear labels in Update Pop-up, About dialog, and Setup screen (`APK (Non-Root)` vs `Root (.zip)` for KernelSU/Magisk).
- **iQOO / Vivo Funtouch OS & Non-Root Incoming Call Crash Fix:** Removed unnecessary `startForeground()` from `InCallService.onCallAdded()` (preventing async `RemoteServiceException` / `BadForegroundServiceNotificationException` crashes on Android 14/15).
- **Official `NotificationCompat.CallStyle` + Bitmap `RemoteViews`:** Uses native `CallStyle.forIncomingCall` when Game Mode is OFF and rasterizes all notification icons to Bitmaps (no XML VectorDrawable inflation crashes in SystemUI).
- **Full-Screen Intent & OEM Setup Helpers:** Added Android 14+ `USE_FULL_SCREEN_INTENT` check/shortcut and Vivo/iQOO `Autostart & Background Pop-up` settings helper in Setup.

## v2.5 (Build 16)
- **Non-Rooted Incoming Call Crash Fix:** Fixed `InCallService` background `FOREGROUND_SERVICE_TYPE_MICROPHONE` crash and `RemoteViews` `setBackgroundResource` notification exception on Android 13/14/15 non-rooted devices.
- **Always-Visible Incoming Call UI:** Added `IMPORTANCE_HIGH` (silent) incoming call channel + `fullScreenIntent` (when Game Mode is OFF) + Heads-Up Banner fallback (when Overlay permission is missing in Game Mode) + `ActivityOptions` background launch support.
- **Android 14/15 Ringer & Safety Hardening:** Added `MANAGE_OWN_CALLS`, `ContextCompat.RECEIVER_EXPORTED` in `CallRingerManager`, and full exception guards across Telecom callbacks.

## v2.4 (Build 15)
- **KernelSU & Magisk Native Update Support:** Added `updateJson` in `module.prop` (`module_update.json`) so KernelSU Manager and Magisk Manager show an **Update** button directly in Modules to flash new releases.
- **Startup Update Pop-Up:** App automatically checks GitHub `update.json` at launch and displays an update pop-up when a new release is available.
- **Direct In-App Download (No Chrome):** Update APK and KernelSU `.zip` download directly into your phone's `Download/` folder with live progress %.

## v2.3 (Build 14)
- **App Theme Selector:** 5 Liquid Glass themes (`Obsidian`, `Emerald`, `Ocean`, `Violet`, `Crimson`).
- **Dialpad Number Box with Copy/Paste:** Typed number display moved directly above the number pad with one-tap Paste, Copy, and Clear buttons.
- **Google Account Sync Crash Fix:** Safe in-app Google Account Sync & `.vcf`/`.csv` import dialog.

## v2.2 (Build 13)
- Auto Game Mode detection (`UsageStatsManager` + `AccessibilityService`), Saved Contact name priority over CNAP ID, GitHub Updater & Credits (`Delwar Hussain` / `@delwarcracker`).
