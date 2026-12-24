# Privacy Policy — Zero-PC Controller

Last updated: 2026-12-24

Zero-PC Controller (`com.zeropc.app`) is an open-source Android client for a
**self-hosted** Zero-PC hub that you run on your own computer or cloud VM.

## Summary

- The developer does **not** run any server for this app and does **not**
  collect, receive, sell, rent or share any personal data.
- There are no analytics, crash reporters, advertising SDKs, trackers or
  third-party SDKs that collect data.
- The app has no user accounts and no sign-up.

## Data the app handles

All communication goes directly from your phone to the hub URL you configure
(for example your own VM's Tailscale IP). Nothing is routed through the
developer.

| Data | Where it lives | Why |
| --- | --- | --- |
| Hub URL, selected AI model, theme, terminal session id | On your phone (app preferences) | Remember your setup |
| Chat history, website Studio history, terminal scrollback | On your phone (app preferences / memory) | Show your conversations; clear them in Settings |
| Commands you type in the Shell tab and their output | Sent to your own hub, executed on your own VM | Provide the terminal feature |
| Chat messages, prompts, website prompts | Sent to your own hub, which forwards them to the AI model provider you configured | Generate answers / apps |
| GitHub token, AI provider API keys | Stored **only** on your own hub VM (`~/zero-pc-hub/.env`) | Let your hub talk to GitHub and AI providers; these keys are never stored in the app |

Android cloud backup is disabled (`android:allowBackup="false"`), so app data
is not uploaded to Google Drive backup.

## Permissions

- `INTERNET` — talk to your hub and let your browser open APK update links.
- `ACCESS_NETWORK_STATE` — detect connectivity.

The app does not request location, contacts, camera, microphone, SMS, storage,
or the "install unknown apps" permission. It never downloads or installs APKs
itself; update links open in your browser.

## Security

- API keys and tokens stay on your VM with `chmod 600`; the app never receives
  or stores them.
- Traffic to your hub is protected by your Tailscale/WireGuard tunnel when you
  use the recommended Tailscale setup. Use HTTPS for any public hub URL.
- The hub refuses terminal commands that touch `.env` or secret key files.

## Data deletion

Clearing chat history in Settings (or uninstalling the app) removes the data
stored on your phone. Data on your own hub/VM is under your control.

## Children

The app is not directed to children and does not knowingly collect any data.

## Changes

Updates to this policy are published in this repository. The current version
is always available at
`https://github.com/KohirLyakajiNikhil/zero-pc-app/blob/main/PRIVACY.md`.

## Contact

Open an issue at
`https://github.com/KohirLyakajiNikhil/zero-pc-app/issues`.
