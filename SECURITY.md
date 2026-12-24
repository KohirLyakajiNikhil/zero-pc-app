# Security Policy

## Reporting a vulnerability

Please report security issues privately via GitHub Security Advisories
("Report a vulnerability" on the repository's Security tab) rather than a
public issue. Include affected version, steps to reproduce and impact.

## Design principles

- **Secrets stay on the VM.** GitHub tokens and AI provider keys live only in
  `~/zero-pc-hub/.env` (mode `600`) on the hub VM. The phone app never receives
  or stores API keys; it talks to the hub over your Tailscale network.
- **Tailnet-only hub.** The hub binds to the VM's Tailscale IP
  (`100.x.x.x:8000`), not the public internet. Keep Tailscale enabled on the
  phone and never expose the hub port publicly without TLS and authentication.
- **Terminal guardrails.** `POST /api/terminal/run` executes commands as the VM
  user through the hub, redacts secrets from output, blocks `.env`/key files
  and dangerous commands, and caps output/time. Anyone with access to your
  phone + Tailscale can run commands on the VM — protect both.
- **Updates.** The app never downloads or installs APKs itself and does not
  request `REQUEST_INSTALL_PACKAGES`; it opens the release URL in the browser.
  Release builds are signed only with the private release key held in CI
  secrets (never the public debug key).
- **Open source, no trackers.** No analytics, ads, crash reporters or hidden
  network calls. The app only contacts the hub URL you configure (plus the
  browser opening links you tap).

## Supported versions

Only the latest released version receives security fixes.
