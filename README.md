# Zero-PC Controller (Android)

A modern Jetpack Compose companion app for the Zero-PC headless cloud setup. Everything the web hub does, in a native Android app:

- **Chat** — talks to the live NVIDIA Build models through your VM's hub (`/api/models`, `/api/chat`), with a searchable model picker, multi-turn history saved on-device, collapsible reasoning panels and markdown/code rendering with copy buttons.
- **Build** — triggers GitHub Actions through the hub (`build-apk`, `deploy-web`, `build-controller`), polls run status live, and downloads the APK straight from the `latest-dev` release.
- **Studio** — AI website generator with built-in WebView preview, HTML editor, and one-tap Deploy Live (writes `/site/` on the VM and commits `web-dashboard` on GitHub).
- **Settings** — hub URL (default `http://100.119.54.34:8000`), GitHub PAT, NVIDIA API key, default model, theme (System / Light / Dark), chat history controls.

## Requirements

- The `zero-pc-hub` FastAPI service reachable on your tailnet (default `http://100.119.54.34:8000`).
- Tailscale connected on the phone (the hub is tailnet-only by design).

## Download / install

Every push to `main` builds the debug APK on GitHub Actions and uploads it to the `latest-dev` release:

```
https://github.com/KohirLyakajiNikhil/zero-pc-app/releases/download/latest-dev/app-debug.apk
```

The APK is signed with a fixed debug keystore (`keystore/zero-pc-debug.jks`), so new builds install over older ones.

## Build locally

```bash
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

Stack: Kotlin 1.9.22, AGP 8.4.0, Gradle 8.9, Compose BOM 2024.02.00 (Material 3), OkHttp 4.12.0, minSdk 26 / targetSdk 34.
