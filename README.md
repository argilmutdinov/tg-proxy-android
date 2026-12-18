# TG Proxy

Personal, local Android MTProto proxy. Rust networking core with a Kotlin / Jetpack Compose interface. This is a new, independently branded continuation of the open-source Android fork, not an official Telegram or Cloudflare app.

## Version 0.1.0

- Glass light and dark themes (system/manual), Russian and English.
- One-button local start/stop, Telegram client selection, proxy-link copy.
- Live connection and traffic counters obtained from the native engine.
- Local logs, connection settings, Android quick-settings tile and foreground service.
- No ads, donations, analytics or requests to the abandoned Android release feed.

Status “Proxy ready” means the local listener started; it does not certify external connectivity. Public Cloudflare routes and their availability remain external dependencies.

## Download

The Android test package for ARM64 and ARMv7 is available under [Releases](../../releases). Download the APK, not the source archive. This is a debug-signed test build; updates require the same signing key.

## Build on Windows

Run `build-test-apk.ps1` from PowerShell. It locates the previously installed SDK or bootstraps the official tools, builds the native ARM64 and ARMv7 libraries, and creates a debug-signed universal APK in `app/release`. Existing preview and original apps use different package IDs but should not listen on the same local port simultaneously.

## Upstream and license

This project incorporates and modifies [amurcanov/tg-ws-proxy-android](https://github.com/amurcanov/tg-ws-proxy-android), under GPL-3.0, itself based on [Flowseal/tg-ws-proxy](https://github.com/Flowseal/tg-ws-proxy), under MIT. See LICENSE and LICENSE-UPSTREAM-MIT. Changes dated 2026-12-18 include CF retry logic, an original Glass interface, removal of donation and obsolete update UI, rebranding, and live traffic-display wiring. Original copyright and license notices are retained.

**Security limitation:** the inherited WebSocket TLS configuration in `src/ws.rs` disables certificate and handshake-signature verification. This permits an active network intermediary to impersonate the TLS endpoint. This test build is not an anonymity service or a security-hardened proxy. Before a stable public release, review the TLS trust model, test across networks and Android devices, and configure a persistent release-signing key.

## CI

GitHub Actions builds a universal debug APK for CI testing; stable public releases need a persistent signing key and a dedicated repository release channel.
