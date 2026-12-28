# Crescent & Skylight

This repository contains **Crescent**, a minimal liquid-glass Android home launcher, and **Skylight**, a weather app powered by Open-Meteo.

- **Crescent** comes with **Skylight** prepackaged inside its App Drawer.
- **Skylight** is also built as a standalone APK that works on its own without Crescent. If both are installed, Crescent launches the standalone Skylight app.

## Downloads

Prebuilt APKs are published automatically in [GitHub Releases](../../releases):

- **`Crescent-V1.0.0.apk`** — Crescent Launcher (includes Skylight)
- **`Skylight-V1.0.0.apk`** — Standalone Skylight Weather

## Features

### Crescent Launcher
- Liquid-glass UI with frosted blur, gyroscope tilt physics, and smooth spring animations
- Customizable **5×6** home grid (expands to **5×8** when the top clock header is turned off)
- Multiple home screen pages with drag-and-drop placement
- Support for built-in Crescent widgets and real Android system widgets with 4-corner drag-to-resize
- App Drawer, Quick Shade, Pulse Pill, and customizable Bottom Bar

### Skylight Weather
- Current conditions, hourly forecast, and 10-day forecast via Open-Meteo
- Detailed metric sheets (air quality, UV index, wind, precipitation, sunrise/sunset, moon phase, and more)
- Saved cities, city search, and optional current location

## Project Structure

- `:app` — Crescent Launcher (`com.aistudio.prismhome.vqkznt`)
- `:skylight` — Standalone Skylight Weather (`com.aistudio.skylight.wxapp`)
- `:skylight-core` — Shared Skylight UI, data layer, and resources

## Build Locally

Requirements: **JDK 21** and the **Android SDK** (compileSdk 37).

```bash
# Build Crescent Launcher APK
./gradlew :app:assembleDebug

# Build standalone Skylight APK
./gradlew :skylight:assembleDebug
```

## GitHub Actions Releases

Two independent workflows build APKs with the latest stable Gradle and publish them to GitHub Releases:

- **Crescent:** `.github/workflows/android-release.yml` (tags: `Crescent-V*`, `crescent-v*`, `V*`, `v*`)
- **Skylight:** `.github/workflows/skylight-release.yml` (tags: `Skylight-V*`, `skylight-v*`)

Both workflows can also be triggered manually from the **Actions** tab with an optional version input.

### Release Signing Secrets

To produce release-signed APKs, add these secrets under **Settings → Secrets and variables → Actions**:

- `RELEASE_KEYSTORE_BASE64` — Base64-encoded PKCS12 keystore (key alias: `upload`)
- `STORE_PASSWORD` — Keystore password
- `KEY_PASSWORD` — Key password

If these secrets are not set, the workflows fall back to building installable debug-signed APKs.
