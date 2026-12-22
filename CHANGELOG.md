# Changelog — Zero-PC Controller

All notable changes to the Zero-PC Controller Android app (`com.zeropc.app`).
Every released version has a section here. CI copies the matching section into
the `latest-dev` GitHub release body, and the hub returns it from
`/api/app/update` so the app can show "What's new" before you update.

## [1.6.0] - 2026-12-22

### New
- **New hub by default** — the app now connects to the new Zero-PC hub VM at `http://100.85.40.17:8000` (Tailscale). Saved hub URLs pointing at the old VM are migrated automatically; custom URLs you entered are kept.
- **Cloud tab — manage GCP from your phone** — see every Compute Engine instance in the project (status, machine type, zone, internal/external IP, age) and start, stop, reset, suspend or resume other VMs with confirmation dialogs and live status polling. The hub's own VM is protected from stop/reset/suspend so the phone can't cut itself off.
- **Create new apps from Chat** — the hub agent now has VM power: `run_vm_command` runs bash on the VM (apt, systemd logs, Docker, Node, Android SDK/Gradle, gh, gcloud), `create_project` scaffolds a new GitHub repo from a Jetpack Compose Android template or a zero-dependency Node fullstack web template, `build_project` builds a signed release APK on the VM with the project's own keystore (outside git) and uploads it to the repo's `latest-dev` release, and `deploy_web_project` / `stop_web_project` run web apps as systemd services bound to the Tailscale IP.
- **Custom projects in Build tab** — apps created from chat appear in Build with status, Build/Rebuild APK, Download APK (opens in browser), Deploy live / Open live / Stop service and repo links. Custom Android builds are followed live while they run on the VM.

### Improved
- Hub v3.6: dev agent can take up to 10 steps / 24 tool calls per request, `get_vm_status` includes RAM/disk/load/services/installed tooling and custom project names, and repo tools work with every custom project repo.
- Build tab refreshes GitHub Actions status and custom project builds automatically while work is running.
- Settings → About describes the new hub VM, GCP controls and app-building powers.

### Security
- VM shell tool scrubs API keys/tokens from output and refuses `.env`, keystores, gcloud credential files, stopping/restarting the hub service, killing the hub process, reboots and destructive disk commands.
- GCP actions use the VM's service account (`roles/compute.instanceAdmin.v1`); stop/reset/suspend on the hub VM are blocked in both the API and the agent tool, and the Cloud tab hides them.
- Same private release signing key and browser-handoff updates: no in-app APK downloads, no installer launching, no `REQUEST_INSTALL_PACKAGES`.

## [1.5.0] - 2026-12-22

### New
- **Connection error tracking** — every failed hub request (chat, website, models, status, updates) is recorded with the endpoint, timestamp and error message so you can see exactly what went wrong when the connection drops. Tap the error to clear it.
- **Agent output now shows done vs failed actions** — when the dev agent runs GitHub/VM tools, successful actions are marked ✓ and failed ones ✗, with a clear "ask me to continue" prompt if work is still pending after the step limit.

### Improved
- Hub request logging middleware logs every incoming request (client IP, method, path, status, duration) on the VM for diagnostics.
- Website generation error messages now include which hub endpoint failed.
- Better model guidance: prefer `kilo/upstage/solar-mini-4-5-free`, `kilo/kilo-auto/free` or `kilo/nvidia/nemotron-3.5-lightning:free` for website generation — large VLM models can time out on long HTML.

## [1.4.0] - 2026-12-21

### New
- **Model reasoning effort control** — choose None / Low / Medium / High in the model picker. Effort is sent to NVIDIA Build and OpenRouter reasoning models so you can trade speed for depth on demand. Default is None for the fastest responses.
- **Conversation continuity** — Chat and Website Studio show a "Resumed previous conversation / site work" banner when your message history is restored after a reconnect or app restart, so you can keep going instead of starting over.

### Improved
- Website generation accepts the effort hint too — use "None" for the fastest page builds, or higher effort for more complex layouts.
- Clearer model guidance in Studio: slower VLM models can time out on long HTML; prefer `kilo/upstage/solar-mini-4-5-free`, `kilo/kilo-auto/free` or `kilo/nvidia/nemotron-3.5-lightning:free` for website generation.

## [1.3.0] - 2026-12-21

### New
- **GitHub + VM agent in Chat** — the hub's chat is now an agent with tools for your repos and VM. It can check hub + GitHub status, list/read files, view commit history, write or delete files as commits on `main`, trigger Android builds/deploys and check runs/releases. Chat bubbles show every action it took (pass/fail) and tappable link chips, so APK links open directly in your browser.
- **Keyless free AI providers** — Kilo Gateway (`kilo/...` free models like Kilo Auto Free, Upstage Solar Mini 4.5, Recursive Flint and NVIDIA Nemotron free) and Free.ai (`freeai/auto`, `freeai/auto-coding`, `freeai/auto-reasoning`) work without any API key. Ping & refresh sweeps them automatically; an optional Kilo key in Settings raises rate limits.
- **Conversational Website Studio** — describe the site, then keep chatting to refine it. Each message sends the current HTML plus the chat thread to the hub, the preview updates live, and **Start fresh** begins a new site. Studio remembers your page and conversation on the phone.
- **Release notes in App updates** — Settings → App updates now shows what's new in the latest build next to the browser download button.

### Improved
- Website generation uses a bigger token budget, checks that the page is complete (`<html>`, `<body>`, visible content, closing tags) and automatically continues when the model gets cut off. Incomplete pages are rejected before preview/deploy instead of silently shipping a truncated, blank page.
- Chat model picker labels Kilo and Free.ai models, and the model list keeps following live ping health.
- Deploy Live writes `/site/` on the VM immediately and commits `index.html` to GitHub, as before.

### Security
- Same private release signing key as v1.2.0: browser-handoff updates, no `REQUEST_INSTALL_PACKAGES`, no in-app APK downloading or installer launching.

## [1.2.0] - 2026-12-21

### Fixed
- **Play Protect friendly updates** — removed `REQUEST_INSTALL_PACKAGES`, the in-app APK downloader/installer and the FileProvider. "Download in browser" now hands the APK link to the phone's browser, which downloads it and opens the system installer.
- **Release signing** — distributed builds are signed with a private release keystore stored only in GitHub Actions secrets (never the public debug key in the repo). The first v1.2.0 install over an older debug-signed build needs one uninstall; every later release installs in place over it.
- CI uploads the release-signed `app-release.apk` to the `latest-dev` release and removes the old `app-debug.apk` asset.

## [1.1.0] - 2026-12-21

### Added
- **Ping-based model health refresh** — the hub pings every chat-capable model, hides unreachable ones and sorts the fastest healthy models first. Nothing is hard-coded; models recover automatically on a later successful ping.
- **In-app update check** (`/api/app/update`) with a download action for the newest release.
- **Free provider keys in Settings** — OpenRouter, Google Gemini, Groq and Pollinations, plus a provider-aware model picker with free badges and ping latency.

### Changed
- Model selector shows provider labels and "free" tags; Settings shows API-key status pills.

## [1.0.0] - 2026-12-21

### Added
- Initial release of **Zero-PC Controller**: a Jetpack Compose Android app with four tabs — Chat, Build, Studio and Settings — for the Zero-PC headless cloud hub (Tailscale-only FastAPI orchestrator on a GCP VM).
- Chat with models served by the hub (NVIDIA Build), on-device history, model picker, and markdown/code rendering with copy buttons.
- Build tab to trigger GitHub Actions APK builds and website deploys and follow run status.
- Studio website generator with WebView preview, HTML editor and Deploy Live to the VM + GitHub.
- Settings for hub URL, GitHub token, NVIDIA API key, default model and theme.
