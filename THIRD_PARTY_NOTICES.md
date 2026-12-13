# Third-party notices

Gasolum is free software released under the **GNU General Public License
version 3** (`GPL-3.0-only`). The full text is in [`LICENSE`](LICENSE).

The application bundles or depends on the components below. Their licences are
compatible with GPL-3.0 and their notices are preserved.

## Runtime dependencies

| Component | Version | Licence | Notes |
|---|---|---|---|
| MapLibre Native Android | 13.8.0 | BSD-2-Clause | Map rendering. Prebuilt `.so` libraries come from Maven Central. |
| BRouter (vendored source) | 1.7.10 | MIT | Offline routing engine. See [`thirdparty/brouter/NOTICE.md`](thirdparty/brouter/NOTICE.md). |
| Osmosis OSM Binary | 0.48.3 | LGPL-3.0 | PBF parsing for the offline search index. |
| Protocol Buffers Java | 3.12.2 | BSD-3-Clause | Transitive dependency of Osmosis. |
| Ktor | 3.6.2 | Apache-2.0 | HTTP client (CIO engine). |
| Koin | 4.2.2 | Apache-2.0 | Dependency injection. |
| Kotlin standard library and kotlinx (coroutines, serialization, datetime, io) | 2.5.0 / current | Apache-2.0 | Language runtime and libraries. |
| AndroidX: Room, Compose, WorkManager, DataStore, Lifecycle, Activity, Core | current | Apache-2.0 | Jetpack libraries. |
| SLF4J (api + nop) | 2.0.20 | MIT | Logging facade; the no-op provider keeps logcat quiet. |
| JUnit 5 | 5.11.4 | EPL-2.0 | Unit tests only; not shipped in the APK. |

### LGPL-3.0 note

`osmosis-osm-binary` is licensed under LGPL-3.0, which can be combined with a
GPL-3.0 work. The full corresponding source of Gasolum (including the build
files that link this library) is published at
<https://github.com/apemay/gasolum>, which satisfies the relinking
requirement. The library itself is used unmodified.

## Map data

| Source | Licence | Attribution |
|---|---|---|
| OpenStreetMap | ODbL 1.0 | © OpenStreetMap contributors |
| Geofabrik extracts | ODbL 1.0 | © OpenStreetMap contributors, extract by Geofabrik |
| OpenFreeMap (styles/tiles) | MIT (code) / ODbL (data) / OpenMapTiles schema | © OpenMapTiles, © OpenStreetMap contributors |
| BRouter `.rd5` segments | ODbL 1.0 (derived from OSM) | © OpenStreetMap contributors |

## Fuel price data

| Source | Licence | Notes |
|---|---|---|
| MITECO (Spain) | CC BY 4.0 | Cite the source and the last update date. |
| Roulez-Éco (France) | Licence Ouverte 2.0 | Attribution required. |
| DGEG (Portugal) | No explicit licence | Unofficial internal API; marked as such in the app. |

## Trademarks

Product names, logos and brands are property of their respective owners. They
are used only for identification and do not imply endorsement.
