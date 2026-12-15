<div align="center">

<img src="docs/assets/gasolum-icon.png" alt="Gasolum" width="112" />

# Gasolum

**Official fuel prices and real on-device detours for Spain, France and Portugal.**

Native Android · free software (GPLv3) · no ads, no trackers, no own servers.

[**Español**](README.es.md) · **English**

[![Latest release](https://img.shields.io/github/v/release/apemay/gasolum?include_prereleases&style=for-the-badge)](https://github.com/apemay/gasolum/releases/latest)
[![License: GPLv3](https://img.shields.io/badge/license-GPLv3-2E7D32?style=for-the-badge)](LICENSE)
[![Android 8+](https://img.shields.io/badge/Android-8%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)

[![Download APK](https://img.shields.io/badge/Download-APK-2E7D32?style=for-the-badge&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)
[![Ko-fi](https://img.shields.io/badge/Ko--fi-apemay-FF5E5B?style=for-the-badge&logo=ko-fi&logoColor=white)](https://ko-fi.com/apemay)
[![GitHub Sponsors](https://img.shields.io/badge/GitHub-Sponsors-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/apemay)
[![GitHub stars](https://img.shields.io/github/stars/apemay/gasolum?style=for-the-badge&label=GitHub%20Stars&logo=github&logoColor=white)](https://github.com/apemay/gasolum/stargazers)

</div>

---

## Why Gasolum

- **Real detour, not a straight line.** It calculates the actual extra time and distance to leave your route, refuel and continue. BRouter runs on the phone; no routing server is used.
- **Official prices.** Spain (MITECO), France (Roulez-Éco) and Portugal (DGEG), downloaded by your phone.
- **Privacy first.** No accounts, no advertising, no analytics, no trackers and no servers run by the project. Your location stays on the device.
- **Works offline where it matters.** Download map regions for address search; routes and detours are calculated locally.
- **Native and lightweight.** Kotlin, Jetpack Compose, Material 3, MapLibre and BRouter. Android 8 or newer.

## Supported countries

Gasolum currently covers Spain, France and Portugal.

<div align="center">
  <img src="docs/assets/countries-map.png" alt="Map of Europe highlighting Spain, France and Portugal" width="520" /><br/>
  <sub>Map data: Natural Earth (public domain).</sub>
</div>

## Routing runs on your phone

Route calculation does not use any public or private server. Gasolum bundles BRouter and runs it on the device. The required local routing segments are downloaded when needed; after that, routes and detours are calculated offline. Your origin, destination and route never leave the phone.

Map tiles, price downloads and optional online address search are separate features; they are explained in [Privacy](#privacy).

## Screenshots

<div align="center">
<table>
<tr>
<td><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/1_mapa.png" alt="Map and nearby stations" width="240" /></td>
<td><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/2_lista.png" alt="Station list" width="240" /></td>
<td><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/3_ficha.png" alt="Station details" width="240" /></td>
<td><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/4_ruta.png" alt="Route detours" width="240" /></td>
</tr>
</table>
</div>

## Download

1. Open the **[latest release](https://github.com/apemay/gasolum/releases/latest)**.
2. Download `gasolum-<version>.apk` on your Android phone.
3. Open it and allow installation from unknown sources if Android asks.
4. Optionally verify the `SHA-256` checksum published with the release.

F-Droid and IzzyOnDroid are planned after the first public release.

## Privacy

Gasolum has no accounts, ads, analytics or own servers.

- **Location** is used only to show nearby stations and centre the map. It is not sent to the project.
- **Prices** are fetched directly from the official sources listed above.
- **Routing** runs locally with BRouter. No public or private routing server receives your origin, destination or route. The local routing segments are downloaded separately.
- **Maps** use OpenFreeMap (vector tiles) or Esri World Imagery in satellite mode.
- **Online address search** is optional and uses Photon. It can be disabled in Settings; offline address search works with downloaded regions.
- **Settings backups** are JSON files created and restored locally through Android's file picker. The project never receives them.

## Support the project

Gasolum is free software. If it saves you money on the road, you can support its maintenance:

- [**Ko-fi**](https://ko-fi.com/apemay)
- [**GitHub Sponsors**](https://github.com/sponsors/apemay)
- [**Star the repository on GitHub**](https://github.com/apemay/gasolum/stargazers)
- Share the app, report bugs or contribute code and translations.

## Build

Requirements: JDK 21, Android SDK 36.

```sh
./gradlew test
./gradlew lint
./gradlew :app:assembleDebug
```

A signed release needs a local `keystore.properties`; without it the release build is unsigned. See [`docs/publishing.md`](docs/publishing.md).

## Project

- [`AGENTS.md`](AGENTS.md) — architecture, conventions and roadmap
- [`docs/`](docs/) — decisions, routing notes and publishing checklist
- [`LICENSE`](LICENSE) — GNU GPL v3.0

Gasolum is not affiliated with MITECO, Roulez-Éco, DGEG, OpenStreetMap, OpenFreeMap, MapLibre, BRouter or Photon.
