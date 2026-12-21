# Zero-PC Controller (Android)

A modern Jetpack Compose companion app for the Zero-PC headless cloud setup. Everything the web hub does, in a native Android app:

- **Chat** - talks to the hub's live model catalog (`/api/models`, `/api/chat`), with NVIDIA Build plus optional free providers (OpenRouter, Gemini, Groq, Pollinations), a searchable model picker with ping-based health sorting, multi-turn history saved on-device, collapsible reasoning panels and markdown/code rendering with copy buttons.
- **Build** - triggers GitHub Actions through the hub (`build-apk`, `deploy-web`, `build-controller`), polls run status live, and downloads APKs from the `latest-dev` release.
- **Studio** - AI website generator with built-in WebView preview, HTML editor, and one-tap Deploy Live (writes `/site/` on the VM and commits `web-dashboard` on GitHub).
- **Settings** - hub URL (default `http://100.119.54.34:8000`), GitHub PAT, NVIDIA + free-provider API keys, default model, model health ping/refresh, app updates, theme (System / Light / Dark), chat history controls.

## Requirements

- The `zero-pc-hub` FastAPI service reachable on your tailnet (default `http://100.119.54.34:8000`).
- Tailscale connected on the phone (the hub is tailnet-only by design).

## Download / install

Every push to `main` builds the **release** APK on GitHub Actions and uploads it to the `latest-dev` release:

```
https://github.com/KohirLyakajiNikhil/zero-pc-app/releases/download/latest-dev/app-release.apk
```

## Signing

- Distributed builds are signed with a **private release keystore** that is NOT in this repository. CI reads it from GitHub Actions secrets:
  `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
- The committed `keystore/zero-pc-debug.jks` is used only for local `debug` builds. Its key is public, so it must never sign distributed builds — Play Protect treats updates signed with a public debug key as untrusted, and anyone could forge an "update".
- The same release key signs every build, so once a release build is installed, later updates install in place over it (Android checks the signature match).
- Older builds (v1.0.0 / v1.1.0) were debug-signed. Because the signing key changed, the first release-signed install (v1.2.0+) requires uninstalling the old app once. After that, updates install in place.

## In-app updates (Play Protect friendly)

Settings → **App updates** → **Check for update** asks the hub (`/api/app/update?version_code=N`) whether the `latest-dev` release has a newer `version_code` (read from the release body written by CI). If so, **Download ... in browser** opens the APK URL in the phone's browser; the browser/Download manager handles the download and the system installer.

The app deliberately does **not** declare `REQUEST_INSTALL_PACKAGES`, does not download APKs itself and does not launch package installers. That self-updating pattern (sideloaded + debug-signed + install-packages permission + downloading an APK) is what makes Play Protect flag an app as harmful. With the browser handoff, this app is just a normal chat/control client.

## Build

```bash
# Local debug build (debug-signed)
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk

# Release build (requires the release keystore env vars)
export RELEASE_KEYSTORE_PATH=/path/to/zeropc-release.jks
export RELEASE_STORE_PASSWORD=... RELEASE_KEY_ALIAS=zeropc RELEASE_KEY_PASSWORD=...
./gradlew assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

Stack: Kotlin 1.9.22, AGP 8.4.0, Gradle 8.9, Compose BOM 2024.02.00 (Material 3), OkHttp 4.12.0, minSdk 26 / targetSdk 34.
