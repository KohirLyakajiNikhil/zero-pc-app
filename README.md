# Zero-PC Controller (Android)

A modern Jetpack Compose companion app for the Zero-PC headless cloud setup. Everything the web hub does, in a native Android app:

- **Chat** - talks to the hub's live model catalog (`/api/models`, `/api/chat`). The hub runs a **GitHub + VM dev agent** with tools to check VM/GitHub status, list/read files, list commits, commit or delete files on `main`, trigger Android/web workflows and check builds/releases. Assistant bubbles show every action taken (pass/fail), tappable link chips (APK links open in your browser) and the final answer. Models include NVIDIA Build, keyless **Kilo Gateway** (`kilo/...` free models) and **Free.ai** (`freeai/auto`, `auto-coding`, `auto-reasoning`), plus optional keyed providers (OpenRouter, Gemini, Groq, Pollinations). Searchable model picker with ping-based health sorting, multi-turn history saved on-device, collapsible reasoning panels and markdown/code rendering with copy buttons.
- **Build** - triggers GitHub Actions through the hub (`build-apk`, `deploy-web`, `build-controller`), polls run status live, and downloads APKs from the `latest-dev` release.
- **Studio** - conversational AI website builder: describe a site, then keep chatting to refine it (each message sends the current HTML + thread to the hub). Built-in WebView preview, HTML editor, **Start fresh** for a new site, **Load current** from the live `/site/`, and one-tap Deploy Live (writes `/site/` on the VM and commits `web-dashboard` on GitHub). Generation auto-continues on truncation and the hub rejects incomplete HTML.
- **Settings** - hub URL (default `http://100.119.54.34:8000`), GitHub PAT, NVIDIA + optional Kilo/free-provider API keys, default model, model health ping/refresh, app updates with **release notes ("What's new")** shown before downloading, theme (System / Light / Dark), chat history controls.

## Release notes

Every released version has a section in [`CHANGELOG.md`](CHANGELOG.md). CI (`build.yml`) reads the matching section for the `versionName` in `app/build.gradle.kts` and writes it into the `latest-dev` GitHub release body between `<!-- release-notes -->` markers. The hub parses that into `release_notes` on `/api/app/update`, and Settings → App updates renders it under the download button. Bump `versionCode`/`versionName`, add the new `CHANGELOG.md` section, push to `main`.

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
