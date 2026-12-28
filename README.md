<div align="center">

<img src="docs/assets/gasolum-icon.png" alt="Gasolum" width="112" />

# Gasolum

**Official fuel prices and real road detours across Southern Europe — calculated right on your device.**

The official Gasolum app is and will remain free: no ads, no paywalls.

Native Android · Open-source (GPLv3) · No ads, no trackers, no backend servers.

**English** · [**Español**](README.es.md)

[![Download APK](https://img.shields.io/badge/Download-APK-2E7D32?style=flat-square&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)

[![Latest release](https://img.shields.io/github/v/release/apemay/gasolum?include_prereleases&style=flat-square)](https://github.com/apemay/gasolum/releases/latest)
[![License: GPLv3](https://img.shields.io/badge/license-GPLv3-2E7D32?style=flat-square)](LICENSE)
[![Android 8+](https://img.shields.io/badge/Android-8%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)


</div>

---

## Why Gasolum? *(Yes, yet another fuel price app)*

There are dozens of fuel price apps on Android, and most share the same problems: full-screen ads when you are in a hurry, hidden trackers, and “straight-line” distances that send you on a 15-minute detour just to save two cents per litre.

Gasolum was built to fix that:

- **Real detours, not straight-line tricks.** A station 300 metres away on the other side of a motorway can cost you 10 minutes. Gasolum calculates the real extra time and distance to leave your route, refuel and rejoin it.
- **100% local, offline calculation.** Both routes and detours are calculated on your phone with BRouter. Once the road segments for your area are downloaded, it works without internet. Town and station searches work offline too; street search requires the optional index. Map tiles and up-to-date official prices still need a connection.
- **No ads, accounts or tracking.** Open the app, check the price and drive. Zero telemetry, zero analytics and no backend server collecting your journeys or location.
- **Built for crossing borders.** One map with official prices from Spain, France, Portugal, Italy, Slovenia and Croatia, with no need to switch apps when you travel.
- **Routes on your terms.** Avoid tolls, motorways, expressways, unpaved roads or ferries according to your preferences (they apply to the base route and every detour).
- **Smart route caching.** Your last route and its detours are stored locally so they can be restored instantly when you reopen the app, recalculating only when you change a setting, the cached segments or the price data.
- **Native, lightweight and open.** Built from scratch in Kotlin and Jetpack Compose (Material 3) with MapLibre under GPLv3.

## Supported countries

Prices downloaded directly from open government portals, with no intermediary:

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

**Why these 6 countries?** Gasolum has no backend servers of its own and never asks for personal API keys, so it only integrates official sources with direct public access. Countries such as Germany (which requires a personal TankerKönig key) or the United Kingdom (which requires OAuth credentials and a UK IP) are left out to keep the app private and free of technical configuration, while other European countries do not yet publish open data. Additional European sources reviewed in 2026 are documented in [`docs/country-expansion.md`](docs/country-expansion.md). Source status is checked automatically every day to catch outages; see the [healthcheck](docs/healthcheck.md).

## Key features

### Savings, vehicles and discounts

- **Vehicles and refuelling:** Set up multiple vehicles, log your refuels, and track your real savings against your local area, route, or national median.
- **Custom discounts:** Create brand or station-specific rules (€/L or %) that apply directly across the map, lists, and route calculations.
- **Price history:** 30-day price trend charts for stations in Spain.

### Map and navigation

- **Clear detour view:** Instantly tell apart the shared route (green), bypassed road (grey), and detour (blue) with directional fork and merge markers.
- **Smart prices and colours:** Optionally display net prices alongside brand logos inside pins, and switch between per-country or cross-border colour scales.
- **Quick maximum-price filter:** Instantly hide stations above your chosen price cap using a vertical slider.
- **Flexible navigation:** Swap origin and destination with one tap and launch turn-by-turn directions in your preferred GPS app.

### Data, backups and privacy

- **Verifiable price freshness:** Check when each station's snapshot was last updated and inspect detailed feed logs in *Settings → Source status*.
- **Local backups:** Export and restore vehicles, favourites, refuelling history, discounts, and settings as local JSON files — even during initial setup.
- **Optional OpenStreetMap facilities:** Check whether a station offers toilets, a shop, car wash, air, water, or motorhome access.

## Screenshots

<div align="center">
<table>
<tr>
<td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_mapa.png" alt="Map and nearby stations" width="240" /></td>
<td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_lista.png" alt="Station list" width="240" /></td>
<td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_ficha.png" alt="Station details" width="240" /></td>
<td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_ruta.png" alt="Route detours" width="240" /></td>
</tr>
</table>
</div>

## Public price archive and brand logos

### Price archive fallback

By default, Gasolum downloads prices directly from official sources. As an optional safety net, it can query a public data-only branch of this repository when an official portal fails or returns an empty response.

This fallback is updated every 12 hours through GitHub Actions and contains only snapshots from sources whose licence permits redistribution: **MITECO** (Spain, CC BY 4.0), **Roulez-Éco** (France, Licence Ouverte 2.0) and **MIMIT** (Italy, IODL 2.0). It does not replace official sources. Portugal, Slovenia and Croatia are not included yet because their terms do not clearly allow redistribution, so they are always downloaded directly from their official websites.

### Brand logos

Map pins and station cards can show each chain’s logo instead of the generic pump icon. All logos are bundled inside the app (they are not downloaded from the internet and generate no network requests) and have a verified public-domain, CC0, CC BY 3.0 or CC BY-SA 4.0 licence, detailed in [BRAND_LOGOS.md](BRAND_LOGOS.md) and in the app’s About screen. You can disable them in **Settings → Map → Show brand logos**.

Brand names and logos belong to their respective owners and are used only to identify each station, with no implied affiliation or sponsorship.

## Privacy

Gasolum has no accounts, ads, trackers or backend servers. Everything stays on your device:

- **Location:** Used solely to centre the map and find nearby stations; it never leaves your device.
- **Routes and detours:** Calculated entirely on-device with BRouter once routing segments are downloaded.
- **Network connections:** Limited to downloading official prices, map tiles (OpenFreeMap with the OpenMapTiles schema / Esri satellite), optional address searches (Photon), the optional GitHub price archive and, only if enabled, OpenStreetMap services via Overpass.
- **Backups:** Saved and restored as local JSON files through Android’s native file picker.

## Installation and contributing

### Download

Get the signed APK from [GitHub Releases](https://github.com/apemay/gasolum/releases/latest) (with SHA-256 checksums) or follow updates with [Obtainium](https://obtainium.imranr.dev). F-Droid and other stores may arrive in the future; see [`docs/publishing.md`](docs/publishing.md).

### Build from source

Requires JDK 21 and Android SDK 36 (`./gradlew :app:assembleDebug`). See [`docs/publishing.md`](docs/publishing.md) for signed builds, and [`AGENTS.md`](AGENTS.md) or [`docs/`](docs/) for the project architecture.

### Contributing

Contributions and suggestions are welcome!

- **Bugs and improvements:** Open an issue on [GitHub Issues](https://github.com/apemay/gasolum/issues).
- **Official sources:** Report broken portals or suggest new open government sources by opening an issue.
- **Translations:** The interface is available in 7 languages (English, Español, Français, Hrvatski, Italiano, Português and Slovenščina). Help improve them or add more through an issue.

## License

Gasolum is free software released under the **GNU GPL v3.0** licence. The name and logo are covered by the [trademark policy](TRADEMARK.md), and third-party brand logos are documented in [BRAND_LOGOS.md](BRAND_LOGOS.md).

---

<sub>Gasolum is an independent open-source project and is not affiliated with any government agency, fuel brand, fuel data provider, or third-party mapping or routing service mentioned.</sub>
