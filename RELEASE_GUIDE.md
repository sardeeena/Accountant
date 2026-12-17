# Release Guide — Accountant Pro

## Build & Configuration Rules
- **Application ID:** `com.aistudio.accountantpro.egxkpz` (set in `app/build.gradle.kts`)
- **Namespace:** `com.example` (preserved for R-class and package stability)
- **SDK Targets:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`
- **Signing:** `signingConfigs` (`release` and `debugConfig`) in `app/build.gradle.kts` are managed by the build environment and must not be altered.
- **Secrets:** Never commit `.env` or API keys. External secrets (e.g., future Gemini or ETA credentials) are injected via AI Studio Secrets / `BuildConfig` or secure backend services.

## Pre-Release Verification Checklist (M10 Target)
1. `./gradlew :app:testDebugUnitTest` passes with 100% pass rate.
2. `./gradlew assembleDebug` / `assembleRelease` succeeds cleanly.
3. All Room schema JSONs exported and migrations tested sequentially from v1 to current.
4. Security audit completed (SQLCipher enabled, backup recovery verified, zero hardcoded credentials).
5. Play Policy audit verified (minimal permissions, app name <= 30 chars, no dynamic code loading).
