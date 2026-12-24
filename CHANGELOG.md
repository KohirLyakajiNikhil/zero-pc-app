# Changelog — Zero-PC Controller

All notable changes to the Zero-PC Controller Android app (`com.zeropc.app`).
Every released version has a section here. CI copies the matching section into
the `latest-dev` GitHub release body, and the hub returns it from
`/api/app/update` so the app can show "What's new" before you update.

## [1.8.1] - 2026-12-24

### Fixed
- **Website Studio no longer times out on NVIDIA** - the NVIDIA reasoning model was burning thousands of hidden reasoning tokens before writing HTML, taking 70-130+ seconds before the first character and hitting the hub's 170-second timeout. Website generation now explicitly disables reasoning (`reasoning_effort: none`), so the first HTML arrives almost immediately and a typical full page finishes in about a minute.
- **Streaming + longer Studio budget** - the hub now streams website generation from the model, so a slow generation cannot trigger a hard 170-second timeout while tokens are still arriving. It can auto-continue if a page is cut off and has a 6-minute overall safety budget.
- **App waits for large pages** - Studio requests now use a longer client timeout (up to 8 minutes) instead of the standard 5-minute chat timeout, and the progress text explains that large pages can take a few minutes.

## [1.8.0] - 2026-12-24

### New
- **Markdown tables in chat** - assistant replies with GitHub-style tables (`| Column | ... |` + `|---|---|`) now render as real tables with a highlighted header row, alternating row stripes, bold/inline-code cells, column alignment (`:---`, `:---:`, `---:`) and horizontal scrolling for wide tables. Previously the raw pipe syntax was flattened into unreadable paragraphs.
- **No more "maximum agent steps" on big builds** - hub v3.9 gives the agent far more room (80 steps / 220 tool calls per round instead of 20 / 36) and **auto-continues automatically** into fresh rounds when a round fills up, instead of stopping and making you type "continue". It keeps making edits, rebuilding, fixing compile errors and verifying the APK/site until the task is actually finished.
- **Long tasks keep their context** - older tool outputs are trimmed automatically inside the hub when the context grows large, so multi-round app/website builds stay within model context limits without losing the current files or build errors.

### Improved
- The agent prompt now explicitly tells the agent to finish long multi-step jobs autonomously, batch independent file edits into one `write_files` call, and never stop halfway to ask you to say continue.
- Follow-up instructions sent while a job is running are still applied, and the job now survives up to 10 rounds / 40 minutes of total work with clear live progress in the chat bubble.
- Reset the known edge case where the final round could end with only an action summary: the agent now always continues automatically and returns a final answer with the download link.

## [1.7.0] - 2026-12-24

### New
- **Shell tab — VM terminal in your pocket** — an SSH-style terminal that runs commands on your hub VM over Tailscale via the hub (`POST /api/terminal/run`). The shell session keeps its working directory between commands, remembers the session across app restarts, supports `sudo`, shows exit code / duration / cwd for each command, lets you select and copy output, and offers one-tap quick commands (`pwd`, `df -h`, `free -h`, `uptime`, `tailscale status`, `docker ps`, hub log, systemd status). Secret files (`.env`, keys, tokens) are blocked by the hub and output is redacted.
- **Keep working while the agent works** — chat now runs agent tasks in the background on the hub (hub v3.7+). You can send extra instructions while the agent is still running: they are delivered straight to the agent and applied before it finishes. If the app is closed and reopened mid-task, it reconnects to the running job.
- **Live agent progress** — the chat typing bubble shows the current step and the latest actions (✓ / ✗) as the agent works, instead of only a spinner.
- **Agent can list and delete repos** — new `list_repos` (every GitHub repo under your account, annotated built-in / custom / can-delete) and `delete_project` (permanently deletes a named custom project/repo, its hub entry, VM workspace, release keystore and web service; built-in Zero-PC repos are protected) tools.

### Improved
- **Chat-driven Android builds now finish and self-repair** — the hub's `get_project_build` waits for the build result and returns compile errors, so the agent fixes the exact failing line, rebuilds, and only replies when the signed APK link is ready (20 agent steps / 36 tool calls).
- **More reliable Android projects** — the Android template uses wildcard Compose imports, and the agent gets a larger tool result budget.
- **No more chat timeouts on long tasks** — chat uses the hub's async job API and polls for progress, so slow models and multi-step builds no longer hit the app's request timeout. On older hubs without async jobs, chat falls back to the blocking endpoint automatically.

### Battery & privacy
- **No background battery drain** — the app has no background services, wakelocks, push SDKs, analytics or ads. Every polling loop (chat job progress, build status, Cloud VM transitions, GCP actions, project builds, model ping) now pauses completely while the app is in the background and resumes instantly when you return; on-screen Build/Cloud polls are cancelled when you switch away or lock the phone.
- Android cloud backup is disabled so chat history and settings stay on your device.
- Settings has a new **Battery & privacy** card explaining exactly what runs and when.

### Open source & Play Store readiness
- **MIT licensed open source** with `LICENSE`, `PRIVACY.md` (Play Store privacy policy), `CONTRIBUTING.md`, `SECURITY.md` and `docs/ARCHITECTURE.md`.
- **No personal defaults baked into source** — the default hub URL is injected at build time (`-Pzeropc.defaultHubUrl`, CI uses the `ZEROPC_DEFAULT_HUB_URL` repository variable). Self-built open-source builds start with a first-run setup that opens Settings for your own hub URL; secrets stay on your VM in `.env`, never in the app.
- **CI builds a signed Android App Bundle** (`app-release.aab`) for Google Play alongside the release APK on every push.
- Settings → About now links to the source, privacy policy and architecture notes, and shows hub/owner repo links from your own hub config.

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
