# Architecture — Zero-PC Controller

This document describes how the Android app is structured, why it is
battery-friendly, and what is needed to ship it on Google Play.

## 1. System overview

```
┌──────────────────────────── Android phone ────────────────────────────┐
│  MainActivity (edge-to-edge, lifecycle bridge)                         │
│    └─ AppRoot (Scaffold: top bar, 6 tabs, snackbar)                    │
│         ├─ ChatScreen      async agent chat + live steps + follow-ups  │
│         ├─ BuildScreen     GitHub Actions runs, custom projects/APKs   │
│         ├─ StudioScreen    conversational website builder              │
│         ├─ TerminalScreen  shell on the hub VM (persistent cwd)        │
│         ├─ CloudScreen     GCP VM list + start/stop/reset              │
│         └─ SettingsScreen  hub URL, keys (write-only), updates, theme  │
│  AppViewModel (single state holder, StateFlow per feature)             │
│  HubClient (OkHttp 4.12 + org.json)  ── https/http over Tailscale ──┐ │
└──────────────────────────────────────────────────────────────────────┼─┘
                                                                       │
                                          Tailscale/WireGuard tunnel   │
                                                                       ▼
┌──────────────────────── Hub VM (GCP, Debian 12) ─────────────────────────┐
│ systemd: zero-pc-hub.service (FastAPI, binds 100.x.x.x:8000)             │
│  /health, /api/models, /api/chat/jobs (+ /messages), /api/config         │
│  /api/terminal/run, /api/github/*, /api/gcp/*, /api/projects/*           │
│  /api/website/*, /api/app/update                                         │
│  Background workers: async agent jobs (_AGENT_JOBS), project builds      │
│  Secrets: ~/zero-pc-hub/.env (600). Per-project keystores in             │
│  ~/.android-keystores (outside git). Projects in ~/projects/<slug>.      │
│  AI providers: NVIDIA Build, Kilo, Free.ai, OpenRouter, Gemini, Groq…    │
└──────────────────────────────────────────────────────────────────────────┘
```

### Why this shape

- **Thin client, smart hub.** All secrets, build tooling, model routing and
  GitHub/GCP credentials stay on the VM. The app is a pure UI/control layer,
  so it is safe to open-source and contains no personal configuration.
- **Self-hostable defaults.** `BuildConfig.DEFAULT_HUB_URL` is injected at
  build time (`-Pzeropc.defaultHubUrl`). The public CI fills it from the
  repository variable `ZEROPC_DEFAULT_HUB_URL`; a plain clone leaves it empty
  and the app opens Settings for first-run hub setup.
- **Single module, clear layers.**
  - `data/HubApi.kt` — DTOs + `HubClient` (OkHttp, JSON), one function per
    hub endpoint. `HubException(message, code)` carries user-safe errors.
  - `AppViewModel.kt` — all feature state (`MutableStateFlow`), coroutines in
    `viewModelScope`, local persistence in SharedPreferences as JSON.
  - `ui/*` — stateless-ish Compose screens that collect state with
    `collectAsStateWithLifecycle` and call ViewModel actions.
  - `ui/Components.kt`, `ui/Theme.kt` — design system (glass cards, gradients,
    pills, dark/light).
  - `ui/Lifecycle.kt` — `rememberIsResumed()` for foreground-only polling.

## 2. Chat: async jobs with live steps and follow-ups

Long agent runs used to time out because the HTTP request stayed open for the
whole run. Now chat is a small state machine backed by hub v3.7+:

1. `POST /api/chat/jobs` returns immediately with `job_id`.
2. The app persists `job_id` (so it reconnects after process death) and polls
   `GET /api/chat/jobs/{id}` while the app is in the foreground.
3. Each poll updates `chatLiveSteps` / `chatActivity`, which `TypingBubble`
   renders as live ✓/✗ steps.
4. If the user sends another message while `chatBusy`, it is posted to
   `POST /api/chat/jobs/{id}/messages`. The hub injects these follow-ups at
   the next agent step boundary or before finishing. If the job already
   ended, the app starts a fresh job with the full history.
5. If `/api/chat/jobs` returns 404 (older hub), the app falls back to the
   legacy blocking `POST /api/chat`.

## 3. Shell tab

`TerminalScreen` posts commands to `POST /api/terminal/run`:

```json
{"session_id": "…", "command": "ls -la", "timeout_seconds": 120}
```

The hub keeps a per-session working directory (updated from `cd`), runs the
command through `bash -lc` with secret redaction and forbidden-command checks,
and returns `{ok, exit_code, output, cwd, timed_out, blocked, duration_ms}`.
The app stores only the session id and last cwd locally; scrollback is memory
only. No SSH keys, ports or extra daemons are needed on the phone — the
Tailscale tunnel already encrypts transport.

## 4. Battery & lifecycle model

Battery drain in an always-connected controller comes from polling loops.
The app enforces a few rules:

- **Foreground flag in the ViewModel.** `MainActivity.onStart/onStop` call
  `vm.setAppVisible(true/false)`. Every ViewModel polling loop uses
  `powerDelay(ms)` = `delay(ms)` then `appVisible.first { it }`. When the app
  is backgrounded the coroutine suspends on the state flow — no timers, no
  wakeups, no network — and resumes the moment the activity is visible again.
  Used by: chat job polling, model health ping, build project polling, GCP
  action waits.
- **Compose polling tied to RESUMED.** `rememberIsResumed()` exposes the
  Activity lifecycle state; `BuildScreen` (GitHub run + project build refresh)
  and `CloudScreen` (GCP transitional state refresh) only run their
  `LaunchedEffect` loops while resumed. Switching tabs disposes the screen
  (single visible tab via `AnimatedContent`), cancelling its loop.
- **No background machinery.** No services, `WorkManager`, alarms, push SDKs,
  receivers or wakelocks. Permissions are only `INTERNET` and
  `ACCESS_NETWORK_STATE`. No analytics/ads/crash SDKs.
- **Cloud backup off.** `android:allowBackup="false"` keeps chat history
  local. Users can clear chat in Settings.

## 5. Open-source & Play Store checklist

Shipped in this repo:

- MIT `LICENSE`, `PRIVACY.md` (public privacy policy URL), `SECURITY.md`,
  `CONTRIBUTING.md`, `README.md`, `CHANGELOG.md` (release notes per version).
- No personal hub IP, owner name, tokens or keys in source. Owner/repo links
  come from the hub config at runtime. `BuildConfig.DEFAULT_HUB_URL` is
  build-time injected.
- CI produces **both** `app-release.apk` (browser updates) and
  `app-release.aab` (Play Store upload bundle), signed with the private release
  key. SHA-256 sums are in the release body.
- `targetSdk = 34`, `minSdk = 26`, JDK 17, no `REQUEST_INSTALL_PACKAGES`, no
  dynamic code loading, no accessibility/notification/storage permissions.
- Data safety answers: no data collected or shared by the developer; app data
  stays on device / user's own hub; data is not sold; users can delete chat
  history in Settings and uninstall to remove local data.
- Cleartext HTTP is allowed because the hub is reached over the Tailscale /
  WireGuard tunnel (or a private LAN); HTTPS hub URLs work too. No public
  cleartext endpoints are used.

For the Play Console submission itself (outside the repo):

1. Create the app in Play Console, upload the `app-release.aab` from the
   latest `latest-dev` release (or promote via CI if desired).
2. Complete the Data safety form using the answers above.
3. Set the privacy policy URL to
   `https://github.com/KohirLyakajiNikhil/zero-pc-app/blob/main/PRIVACY.md`.
4. Fill content rating (utility/productivity, no ads), app access (no login —
   the app is a client for a self-hosted hub the user configures), and ads
   declaration (no ads).
5. Note that Play-distributed builds cannot use the browser-handoff self
   update path; if updating through Play, the in-app update check can remain
   informational. (The APK on GitHub Releases is for sideloaded/self-hosted
   distribution.)
