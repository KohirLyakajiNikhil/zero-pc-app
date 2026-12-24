# Contributing to Zero-PC Controller

Thanks for helping improve Zero-PC Controller! This is an MIT-licensed,
self-hosted Android client for the Zero-PC hub.

## Ground rules

- **Never commit secrets** — no `.env`, no keystores other than the public
  debug keystore (`keystore/zero-pc-debug.jks`), no API keys, tokens or personal
  VM IP addresses. The committed debug key is only for local debug builds.
- **Release builds come from CI** — the private release keystore lives only in
  GitHub Actions secrets. Do not add other signing keys.
- **Keep the app Play Protect friendly** — do not add `REQUEST_INSTALL_PACKAGES`,
  in-app APK downloading or installer launching. Updates are opened in the
  browser.
- **Battery first** — no background services, alarms, wakelocks, push SDKs or
  analytics. Network polling must be lifecycle-aware (foreground only; see
  `powerDelay` in `AppViewModel` and `rememberIsResumed` in `ui/Lifecycle.kt`).
- **No hardcoded personal data** — the default hub URL comes from
  `BuildConfig.DEFAULT_HUB_URL` (Gradle property `zeropc.defaultHubUrl`).

## Making a change

1. Fork and create a branch.
2. Keep changes focused and consistent with the existing Compose style.
3. Bump `versionCode` (+1) and `versionName` (semver) in
   `app/build.gradle.kts` for any user-facing change, and add a matching
   section at the top of `CHANGELOG.md` (`## [x.y.z] - YYYY-MM-DD`). CI copies
   that section into the release notes shown in the app.
4. Open a pull request describing what changed and how you tested it on a
   device/emulator.

## Local build

```bash
# Debug APK (public debug key)
./gradlew assembleDebug

# Release APK + AAB with your own keystore
export RELEASE_KEYSTORE_PATH=/path/to/your.jks
export RELEASE_STORE_PASSWORD=... RELEASE_KEY_ALIAS=... RELEASE_KEY_PASSWORD=...
./gradlew assembleRelease bundleRelease -Pzeropc.defaultHubUrl="http://100.x.x.x:8000"
```

Requirements: JDK 17, Android SDK 34, AGP 8.4.0, Kotlin 1.9.22,
Compose BOM 2024.02.00, minSdk 26 / targetSdk 34.

Leave `zeropc.defaultHubUrl` empty to test the first-run setup flow.

## Pairing with a hub

The app talks to the `zero-pc-hub` FastAPI service. Endpoints used are listed
in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md). A local or desktop hub works
fine for development.

## Reporting bugs

Use GitHub Issues and include app version, Android version, hub version and
clear reproduction steps. Do **not** paste API keys, tokens or `.env` contents.
