<div align="center">

<img src="docs/assets/gasolum-icon.png" alt="Gasolum" width="112" />

# Gasolum

**Official fuel prices and real on-device detours for Spain, France, Portugal, Italy, Slovenia and Croatia.**

Native Android · free software (GPLv3) · no ads, no trackers, no backend servers.

**English** · [**Español**](README.es.md)

[![Download APK](https://img.shields.io/badge/Download-APK-2E7D32?style=flat-square&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)

[![Latest release](https://img.shields.io/github/v/release/apemay/gasolum?include_prereleases&style=flat-square)](https://github.com/apemay/gasolum/releases/latest)
[![License: GPLv3](https://img.shields.io/badge/license-GPLv3-2E7D32?style=flat-square)](LICENSE)
[![Android 8+](https://img.shields.io/badge/Android-8%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)


</div>

---

## Why Gasolum? *(Yes, yet another fuel price app)*

There are dozens of fuel price apps on Android. Most of them share the same problems: **full-screen ads when you are in a hurry**, **tracking SDKs**, and **"straight-line" distances** that send you on a 15-minute detour just to save two cents per litre.

**Gasolum was built to fix that:**

- **Real detours, not straight-line lies.** A station 300 metres away across a highway median can cost you 10 minutes. Gasolum calculates the *actual* extra driving time and distance to leave your route, refuel, and get back on track — directly on your phone and 100% offline.
- **No ads, no accounts, no tracking.** Open the app, check the price, and drive. Zero telemetry, zero analytics, and no backend servers collecting your routes or location.
- **Built for cross-border road trips.** One unified map with official government prices across **Spain, France, Portugal, Italy, Slovenia, and Croatia** — no need to install a different local app every time you cross a border.
- **Optional offline use.** Download regional map data to search addresses and calculate routes or detours without mobile data or signal.
- **Native, fast, and open source.** Written from scratch in Kotlin & Jetpack Compose (Material 3) with MapLibre. Licensed under **GPLv3**.

## Supported countries

Live fuel prices downloaded directly from official government sources — no middleman servers:

<div align="center">
  <img src="docs/assets/countries-map.png" alt="Map of Europe highlighting Spain, France, Portugal, Italy, Slovenia and Croatia" width="680" /><br/>
  <sub>Map data: Natural Earth (public domain).</sub>

<br/>

| Country | Official data source | Status |
| :--- | :--- | :---: |
| 🇪🇸 **Spain** | MITECO (Geoportal Gasolineras) | ✅ Supported |
| 🇫🇷 **France** | Roulez-Éco (prix-carburants.gouv.fr) | ✅ Supported |
| 🇵🇹 **Portugal** | DGEG (Preços dos Combustíveis) | ✅ Supported |
| 🇮🇹 **Italy** | MIMIT (Osservaprezzi Carburanti) | ✅ Supported |
| 🇸🇮 **Slovenia** | Goriva.si / Ministry of Environment | ✅ Supported |
| 🇭🇷 **Croatia** | MZOE (Ministarstvo gospodarstva) | ✅ Supported |

</div>

**Why these 6 countries?** Gasolum has no backend server of its own and never asks you for personal API keys, so it only integrates official government portals with direct, open access from your phone. Countries like Germany (which requires a personal TankerKönig API key) or the United Kingdom (which requires OAuth credentials and a UK IP) are left out to keep the app serverless and private, while most other countries simply lack an official open-data feed.


## More built in

- **Vehicles & refuelling:** Manage multiple vehicles (with custom consumption, tank size, and usual fill), log refuellings, and see your estimated savings against local prices.
- **Smart price colours:** Highlight cheap and expensive stations using either each country's local price scale or one unified scale across borders.
- **Optional OpenStreetMap facilities:** Check if a station has toilets, a shop, car wash, air, water, or motorhome access (disabled by default; details in [Privacy](#privacy)).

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

## Privacy

Gasolum has no accounts, ads, trackers, or backend servers. Everything stays on your device:

- **Location:** Used only to centre the map and find nearby stations; never sent anywhere.
- **Routes & detours:** Calculated 100% locally via **BRouter** once routing segments are downloaded. Your routes never leave the phone.
- **Network:** Used strictly to fetch official fuel prices, map tiles (OpenFreeMap / Esri satellite), optional address searches via Photon, and — only if enabled — OpenStreetMap facility lookups via Overpass. These services receive your IP and, for Overpass, the station coordinates; the optional lookups can be disabled in Settings.
- **Backups:** Plain JSON files exported and imported locally through Android's file picker. They include settings, favourites, navigation state, vehicles and refuelling history; downloaded station prices and map data are not included.


## Installation

### Download
Get the signed APK from **[GitHub Releases](https://github.com/apemay/gasolum/releases/latest)** (with `SHA-256` checksums) or track updates via **[Obtainium](https://obtainium.imranr.dev)**. F-Droid and IzzyOnDroid are planned next.

### Build from source
Requires **JDK 21** and **Android SDK 36**.

```sh
./gradlew :app:assembleDebug
```

See [`docs/publishing.md`](docs/publishing.md) for signed release builds, and [`AGENTS.md`](AGENTS.md) or [`docs/`](docs/) for project architecture.


## Contributing

Contributions and feedback are welcome!

- **Bug reports & feature requests:** Open an issue on **[GitHub Issues](https://github.com/apemay/gasolum/issues)**.
- **Official data sources:** Report broken feeds or suggest open government portals for new countries via an issue.
- **Translations:** Help translate Gasolum into more languages by opening an issue.



## Support & Donations

Gasolum is free software licensed under **[GNU GPL v3.0](LICENSE)**. If it saves you money at the pump, consider supporting its development:


[![Ko-fi](https://img.shields.io/badge/Ko--fi-apemay-FF5E5B?style=flat-square&logo=ko-fi&logoColor=white)](https://ko-fi.com/apemay) [![GitHub Sponsors](https://img.shields.io/badge/GitHub-Sponsors-EA4AAA?style=flat-square&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/apemay) [![Star on GitHub](https://img.shields.io/badge/Star_on_GitHub-181717?style=flat-square&logo=github&logoColor=white)](https://github.com/apemay/gasolum/stargazers)

---

<sub>Gasolum is an independent open-source project and is not affiliated with any government agency, fuel data provider, or third-party mapping and routing service mentioned.</sub>

