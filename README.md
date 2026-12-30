# HomeGate

HomeGate is a minimal, light Material 3 Android app that launches your self-hosted web applications and automatically brings up a built-in WireGuard tunnel **only when you are away from your home network**.

It checks whether a saved web app is directly reachable first—without requiring location permissions or interacting with any standalone WireGuard app on your device—and disconnects its built-in tunnel automatically as soon as HomeGate moves to the background.

## Features

- **Smart Reachability Routing**
  - Probes the target web app's URL/port directly first (no Wi-Fi SSID lookup or location permission needed).
  - If reachable on your **Home LAN** or via an already-active **External VPN**, opens immediately without starting the built-in tunnel.
  - If unreachable, starts the built-in **WireGuard** client (`com.wireguard.android:tunnel` `GoBackend`), verifies connectivity, and loads the page.
- **Foreground-Only Built-In Tunnel**
  - Automatically disconnects its built-in WireGuard tunnel as soon as HomeGate leaves the foreground (while ignoring temporary system dialogs like VPN consent, file picker, and camera prompts).
  - Can be toggled in **Settings → Disconnect on background** (on by default).
- **Multiple Saved Web Apps**
  - Add, edit, pin a default app, switch quickly inside the viewer, and configure per-app probe timeouts and optional custom probe URLs.
  - Optional per-app **Allow self-signed HTTPS** toggle (off by default) for trusted local homelab servers.
- **Simple WireGuard Setup**
  - Import a standard `.conf` file using the system document picker or scan a WireGuard QR code on-device (CameraX + ML Kit).
  - Review masked tunnel details (endpoint, interface IP, allowed IPs, DNS) before saving.
- **Adaptive Minimal Material 3 UI**
  - Supports Android 12+ dynamic colors with a clean teal/slate fallback palette.
  - Adapts cleanly between bottom navigation on phones and a navigation rail on tablets/foldables.
- **Hardened In-App Web Viewer**
  - Top status pill (`Home LAN`, `External VPN`, `WireGuard`, `Connecting…`, `Unreachable`) with quick connection details and reload.
  - Supports mobile/desktop user agents, hardware back navigation through web history, zoom, and opening links in an external browser.

## Tip: Using Alongside Another WireGuard App

HomeGate never queries, controls, or interacts with any external WireGuard client installed on your phone.

- If your existing VPN already reaches the web app, HomeGate reuses it automatically.
- If you keep a separate WireGuard app pointed at the same home server, import a **separate peer keypair and tunnel IP** into HomeGate so both clients stay cleanly isolated on your server.

## Permissions & Privacy

- **WireGuard private keys** are encrypted at rest with **Android Keystore (`AES/GCM/NoPadding`)**, masked in the UI, omitted from logs, and excluded from Android Auto Backup / device transfers.
- **Saved web app URLs & preferences** stay strictly local on your device (Room + DataStore).
- **Permissions used**:
  - `INTERNET` and `ACCESS_NETWORK_STATE` — reachability probes, web viewing, and VPN routing.
  - `CAMERA` (runtime, optional) — requested only when scanning a WireGuard QR code, with a fallback to `.conf` file import.
  - No location permissions and no broad storage permissions.

## Tech Stack

- Kotlin, Jetpack Compose, Material 3 (Dynamic Color)
- `com.wireguard.android:tunnel` (`GoBackend` userspace WireGuard)
- Room & DataStore Preferences
- OkHttp (reachability probes)
- CameraX + ML Kit Barcode Scanning (on-device QR import)
- Android Keystore (`AES/GCM/NoPadding`)

## Building Locally

### Prerequisites
- Android Studio (or JDK 17 + Android SDK matching `app/build.gradle.kts`)

### Build APK
```bash
./gradlew :app:assembleDebug
```
The generated APK will be at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Run Unit Tests
```bash
./gradlew :app:testDebugUnitTest --tests com.example.HomeGateLogicTest
```

### Building a Signed Release APK
Set your keystore environment variables (the project's `release` signing config reads them automatically):
```bash
KEYSTORE_PATH=/path/to/my-upload-key.jks \
STORE_PASSWORD=your_store_password \
KEY_PASSWORD=your_key_password \
./gradlew :app:assembleRelease
```

## Automated GitHub Releases

This repository includes `.github/workflows/release.yml`, which runs unit tests, builds an installable APK, and attaches it to a GitHub Release automatically whenever you push a version tag:

```bash
git tag v1.0.0
git push origin v1.0.0
```

You can also trigger a build manually from the **Actions** tab on GitHub.
