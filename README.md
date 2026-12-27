<div align="center">

<img src="docs/assets/gasolum-icon.png" alt="Gasolum" width="112" />

# Gasolum

**Official fuel prices and real on-device detours across Southern Europe.**

The official Gasolum app is and will remain free, with no ads, payments or donation requests.

Native Android · open-source (GPLv3) · no ads, no trackers, no backend servers.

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

- **Real detours, not straight-line lies.** A station 300 metres away across a highway median can cost you 10 minutes. Gasolum calculates the *actual* extra driving time and distance to leave your route, refuel, and get back on track directly on your phone. Routes are calculated locally with BRouter, so once the necessary road segments are cached, route and detour calculations work offline.
- **No ads, no accounts, no tracking.** Open the app, check the price, and drive. Zero telemetry, zero analytics, and no backend servers collecting your routes or location.
- **Built for cross-border road trips.** One unified map with official government prices across **Spain, France, Portugal, Italy, Slovenia, and Croatia** — no need to install a different local app every time you cross a border.
- **Offline routing, with local calculation.** Routes and detours are calculated locally with BRouter once the necessary road segments are cached on the device. Town and station searches work offline; street search needs the optional offline street index. Map tiles and fresh official prices still require a connection.
- **Route options that respect your preferences.** Avoid tolls, motorways, expressways, unpaved roads and ferries. These strong preferences apply to the base route and every detour, not to the station list.
- **Reusable routes:** The last route and its calculated detours are cached locally. Returning to the Route tab or reopening the app restores them without recalculating, unless an endpoint, a route-relevant setting, the station data or the cached road segments change.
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

**Why these 6 countries?** Gasolum has no backend server of its own and never asks you for personal API keys, so it only integrates official government portals with direct, open access from your phone. Countries like Germany (which requires a personal TankerKönig API key) or the United Kingdom (which requires OAuth credentials and a UK IP) are left out to keep the app serverless and private, while most other countries simply lack an official open-data feed. The additional European sources reviewed in 2026 are documented in [`docs/country-expansion.md`](docs/country-expansion.md). Source uptime is monitored by a daily [source healthcheck](docs/healthcheck.md) workflow that emails the maintainer after two consecutive days of failure.


## More built in

- **Vehicles & refuelling:** Manage multiple vehicles (with custom consumption, tank size, and usual fill), log refuellings, and see your estimated savings against local prices.
- **Custom fuel discounts:** Create local rules by brand or by a specific station. Use fixed €/L or percentage discounts, all fuels or a selection, and a per-station override or exclusion. Final prices are used across the map, list, route and refuelling calculations.
- **Guided first-run tour:** A short four-step tour explains the main controls on first launch; replay it from **Settings → About → Quick tour**.
- **Restore during setup:** The first onboarding screen can import an existing Gasolum backup instead of starting from scratch. It restores settings, vehicles, favourites and refuelling history, then downloads fresh prices for the restored countries.
- **Data and privacy in one place:** Settings brings together permissions, online and offline data controls, OpenStreetMap lookups, map and route downloads, backups and cache management.
- **Honest price freshness:** Station rows and sheets show when the official snapshot behind the price was last verified, and **Settings → Source status** lists the last verified prices and last refresh attempt for every country.
- **Smart price colours:** Highlight cheap and expensive stations using either each country's local price scale or one unified scale across borders.
- **Optional prices on the map:** Show the primary fuel's final price inside each pin, next to the brand logo, including discounts. Off by default.
- **Route swap and navigation choice:** Reverse origin and destination with one tap, and choose which installed navigation app opens a station.
- **Detour preview:** Opening a station on a route shows the base route and the detour together: shared stretches use the green gradient, bypassed road is grey, and the new detour is blue. Closing the sheet keeps that station selected on the map, outlines its pin, and marks the points where the detour forks from and rejoins the route.
- **Map price cap:** A vertical slider on the map hides stations above a chosen maximum price. The location and route maps remember their own limits independently.
- **Price history:** A 30-day chart for Spanish stations, plus an optional public price-archive fallback for Spain, France and Italy when an official feed fails.
- **Optional OpenStreetMap facilities:** Check if a station has toilets, a shop, car wash, air, water, or motorhome access (disabled by default; details in [Privacy](#privacy)).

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

## Price archive fallback

Gasolum normally downloads prices directly from the official government feeds.
As an optional safety net, the app can fall back to a public, data-only branch
of this repository when an official feed fails or returns an empty response.

The archive contains only price/station snapshots for sources whose terms allow
redistribution: MITECO (Spain, CC BY 4.0), Roulez-Éco (France, Licence Ouverte
2.0) and MIMIT (Italy, IODL 2.0). It does not replace the official feeds. The
data branch has its own README with sources, licences and attribution.

Portugal, Slovenia and Croatia are **not** included in the public archive yet:
their terms do not clearly allow redistribution, so the app continues to fetch
them directly from their official portals. They can be added after confirmation
of the relevant terms. This affects only the optional archive, not the live
official connections.



Station pins and the station detail sheet can show the brand logo instead of
the generic pump icon. Brand logos are bundled in the app; Gasolum does not
download logos or call a logo service at runtime. Only logos with a documented
public-domain, CC0, CC BY 3.0 or CC BY-SA 4.0 licence are included. Attribution
and licence links are shown in the app's About screen and in BRAND_LOGOS.md.
Unknown brands keep the generic icon. You can switch all brand logos off in
**Settings → Map → Show brand logos** to use only the generic pump icon.

Brand names and logos are trademarks of their owners and are shown only to
identify the station brand; their use does not imply endorsement. Sources,
licences and the removal procedure are in [BRAND_LOGOS.md](BRAND_LOGOS.md).


## Privacy

Gasolum has no accounts, ads, trackers, or backend servers. Everything stays on your device:

- **Location:** Used only to centre the map and find nearby stations; never sent anywhere.
- **Routes & detours:** Calculated 100% locally via **BRouter** once routing segments are downloaded. Your routes never leave the phone.
- **Network:** Used strictly to fetch official fuel prices, map tiles (OpenFreeMap using the OpenMapTiles schema / Esri satellite), optional address searches via Photon, the optional price-archive fallback on GitHub, and — only if enabled — OpenStreetMap facility lookups via Overpass. These services receive your IP and, for Overpass, the station coordinates; the optional lookups can be disabled in Settings. Brand logos are bundled; they do not cause network requests.
- **Backups:** Plain JSON files exported and imported locally through Android's file picker. They include settings, favourites, navigation state, vehicles, refuelling history and discount rules.


## Installation

### Download
Get the signed APK from **[GitHub Releases](https://github.com/apemay/gasolum/releases/latest)** (with `SHA-256` checksums) or track updates via **[Obtainium](https://obtainium.imranr.dev)**. The IzzyOnDroid submission is prepared for 1.1.0. F-Droid requires six months of public development; see [`docs/publishing.md`](docs/publishing.md) for the current timing and inclusion checklist.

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
- **Translations:** The interface is already available in 7 languages: English, Español, Français, Hrvatski, Italiano, Português and Slovenščina. Help improve existing translations or add new ones by opening an issue.



## License

Gasolum is free software licensed under **[GNU GPL v3.0](LICENSE)**. The name and logo are covered by the [trademark policy](TRADEMARK.md). Third-party brand logos are documented in [BRAND_LOGOS.md](BRAND_LOGOS.md).

---

<sub>Gasolum is an independent open-source project and is not affiliated with any government agency, fuel brand, fuel data provider, or third-party mapping and routing service mentioned.</sub>

