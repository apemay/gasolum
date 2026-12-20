# AGENTS.md — Gasolum project rules and context

> Living document. Any agent (human or AI) working in this repository
> must read it in full before touching code. If an instruction in this file
> conflicts with a one-off request, ask before breaking the rule.

## 1. What Gasolum is

Native Android app, **GPLv3**, no ads, no trackers, no analytics and
**no servers of its own**, for looking up official fuel prices in
**Spain, France, Portugal, Italy, Slovenia and Croatia** and finding **nearby**
or **on-route** fuel stations with the **real detour** computed on the device.

- `applicationId` and base package: **`io.github.apemay.gasolum`**.
- Languages: **EN / ES / FR / HR / IT / PT / SL**.
- Repository: public at <https://github.com/apemay/gasolum>; default branch `develop`, releases on `main`.

## 2. Branches and commits

Model (GitHub Flow with an integration branch):

- **`main`**: releases only. Each version lands via a merge from `develop` and is
  tagged `vX.Y.Z`. Never work directly here.
- **`develop`**: integration branch and the repository's **default branch**.
- **`feat/<topic>`** and **`fix/<topic>`**: short branches per feature, they branch
  off `develop` and return to `develop` with `--no-ff`. For single-session changes
  you may work directly on `develop`.
- **`release/x.y`** (optional): stabilization before merging into `main`.

Commits:

- **By default no agent commits.** If the author explicitly asks for it, the
  agent may create the commit (never `push`, tags or releases without permission).
- Messages in **Conventional Commits** (`feat:`, `fix:`, `chore:`, `docs:`,
  `test:`, `refactor:`), **in English** and with a scope when it adds value
  (`feat(prices): ...`).
- One commit = one self-contained change; if the tree mixes phases, ask
  before splitting the history artificially.

## 3. Hard rules

1. **Zero proprietary dependencies**: no `com.google.android.gms.*`,
   Firebase, Google Maps SDK, Play Services Location, Crashlytics or SDKs with
   closed blobs.
2. **Location**: only `android.location.LocationManager`.
3. **No servers of our own**: no backend, no CDN, no mirrors maintained by the
   author. Everything is downloaded from public third-party sources or computed on
   the device.
4. **`/reference`** (outside this repository, in `Aplicaciones_de_referencia/`)
   is **for reference only** regarding URLs and formats. Copying code,
   layouts, `AsyncTask`, old Retrofit or outdated dependencies from there is
   **forbidden**.
5. **License**: GPL-3.0-only. Every `.kt` file carries the SPDX header:
   `SPDX-License-Identifier: GPL-3.0-only`.
6. **Privacy**: no analytics and no telemetry. `allowBackup="false"`. Never
   send the location to third parties: it is only used to query and render
   locally.
7. **Mandatory, visible attribution** to OSM/OpenMapTiles, MITECO, Roulez-Éco and
   DGEG ("Sources and licenses" screen).

## 4. Stack and versions (verified)

| Component | Version | Notes |
|---|---|---|
| JDK | **21** | AGP 9 requires ≥17; Gradle 9.9.4 works with 21 |
| Gradle | **9.9.4** | AGP 9.5.3 requires ≥9.6 |
| AGP | **9.5.3** | |
| Kotlin | **2.5.0** (external plugin) | requires `android.newDsl=false` and `android.builtInKotlin=false` |
| compileSdk / targetSdk | **36** | `minSdk = 26` |
| Compose BOM | **2025.12.00** | 2026.x BOMs require compileSdk 37 |
| Koin | **4.2.2** | |
| Ktor | **3.6.2** | `ktor-client-core` in `:core`; **CIO** engine in `:app` |
| kotlinx-serialization | **1.13.0** | |
| kotlinx-datetime | **0.8.0** | |
| JUnit | **5.11.4** | only in pure JVM modules |
| Room | **2.8.5** | with **KSP** 2.3.15 (KSP2) |

**AGP 9 constraints** (verified with real builds):

- AGP 9 ships built-in Kotlin (2.2.10) and **forbids** the
  `org.jetbrains.kotlin.android` plugin. But that Kotlin 2.2.10 **can no longer
  read** current kotlinx libraries (kotlinx-serialization 1.13, stdlib 2.4 →
  metadata 2.4). That is why the project uses **external Kotlin 2.5.0** with
  `android.newDsl=false` + `android.builtInKotlin=false` in `gradle.properties`.
- The alternative (built-in Kotlin 2.2.10) would force pinning kotlinx/Ktor to
  old versions; it is discarded.
- The compose and serialization plugins are applied with the same 2.5.0 version.
- Kotlin and Java must target the same `jvmTarget` (**17**) in every module, or
  the build fails with "Inconsistent JVM Target Compatibility".
- If some dependency requires compileSdk 37, **do not bump it blindly**: pin the
  dependency one version behind or update compileSdk in a separate task,
  with a verified build.
- `kotlin.compiler.execution.strategy=in-process` is in `gradle.properties`
  because the Kotlin daemon writes to `$HOME`; it can be removed locally.
- **HTTP engine: CIO, not OkHttp.** `ktor-client-okhttp` 3.6.2 pulls in OkHttp
  5.5.1, which requires compileSdk 37; CIO is pure Kotlin and does not add that
  dependency.
- **Room with KSP2** (2.3.15): `ksp(libs.room.compiler)` in `:app`. KAPT is not
  used.

## 5. Structure

```text
app/                     # Android: Compose UI, DI, data, auto/widget (future)
core/domain/             # Pure Kotlin: models, interfaces, use cases
core/data-parsers/       # Pure Kotlin: Ktor + ES/FR/PT parsers
core/osm/                # Pure Kotlin: street/place extractor from .osm.pbf
thirdparty/brouter/      # BRouter engine v1.7.10 vendored (MIT)
tools/spike/             # Measurement tool (not shipped in the APK)
fastlane/metadata/       # F-Droid metadata
docs/                    # Plan, decisions, data sources
```

Rules:

- `:core:*` **zero `android.*` imports**. Tests in JUnit 5.
- Parsers know nothing about Room or Compose: they return domain models.
- `:app` is the only module that knows about Android, Room, WorkManager and MapLibre.

## 6. Price sources (verified facts)

### Spain — MITECO

- Current endpoint: `https://energia.serviciosmin.gob.es/ServiciosRESTCarburantes/PreciosCarburantes/`
  (`sedeaplicaciones.minetur.gob.es` **is retired**, it returns 503).
- National dump: **12.25 MB** of JSON, **no gzip**, **no ETag or
  Last-Modified**, and `HEAD` returns 405 → **`304` cannot be used**.
- Filters: `FiltroCCAA/{id}`, `FiltroProvincia/{id}` (Madrid ≈ 945 KB),
  `FiltroMunicipio/{id}` (uses internal IDs, not INE) and `FiltroProducto/{id}`.
- Prices with a decimal comma (`"1,599"`), coordinates with a comma, `""` = not sold.
- **No per-station date**: only the global `Fecha` of the dump.
- License **CC BY 4.0**; cite the source and the date.

### France — Roulez-Éco

- `https://donnees.roulez-eco.fr/opendata/instantane` → ZIP with ~12.3 MB of XML
  in **ISO-8859-1** (decode explicitly), 9,839 `pdv`.
- `Last-Modified` + `HEAD` work → use `If-Modified-Since` and handle the 304.
- Prices `valeur="1.863"` (decimal point) and `maj` **per price**.
- Types: 1 Gazole, 2 SP95, 3 E85, 4 GPLc, 5 E10, 6 SP98.
- License **Licence Ouverte 2.0**.

### Portugal — DGEG

- `https://precoscombustiveis.dgeg.gov.pt/api/PrecoComb/PesquisarPostos`
  with `qtdPorPagina` and `pagina`; the full dump is ~13,592 rows and 5 MB.
- **One row per station+fuel** (it has to be pivoted). `Preco="1,599 €"`,
  `DataAtualizacao` per row. `Cache-Control: no-cache`, no ETag, HEAD 405.
- **Internal API of the portal, with no documentation or explicit license**:
  it is the most fragile source. Isolate it and mark the app as an "unofficial
  source".
- Mixed units: LNG €/kg, CNG €/m³ and €/kg → store `unit` per price.

### Configurable URLs (Advanced settings)

- Each country has a default URL in `PriceEndpoints` and the user will be able to
  override it in Advanced settings (empty = default, only `https://`).
- Placeholders: `{provinceId}` (ES), `{page}` and `{pageSize}` (PT). Without
  placeholders, the URL is used as is.
- Details in [`docs/configurable-urls.md`](docs/configurable-urls.md).

### Refresh rules

- Spain: **per visible province/CCAA**, never the national dump by default.
  Default refresh **30 min**; on mobile data, minimum 6 h unless the user
  explicitly requests it.
- France/Portugal: `304` when available; otherwise the configured interval.
- Always show «Updated X ago» (FR/PT) or «Downloaded X ago» (ES).
- Identifiable `User-Agent` with a contact URL. Exponential backoff.

## 7. Data model

- Prices in **thousandths of a euro** (`PriceMillesimal`, integer). Never `Float`.
- `StationId = (country, source id)`. Canonical `FuelType` (§`FuelType.kt`) and
  per-country mapping tables in `:core:data-parsers`.
- `DataFreshness(fetchedAt, officialUpdatedAt?)` so we do not lie about freshness.
- Room: `stations`, `prices`, `source_snapshots` and **FTS4** (Room does **not**
  support FTS5) with `tokenizerArgs = ["unicode61", "remove_diacritics=2"]`.

## 7-bis. Location and background

- Location via the native **`LocationManager`** (`AndroidLocationProvider`): last
  known position and, if there is none, `getCurrentLocation` on API 30+ with an
  8 s timeout. Never Play Services.
- Declared permissions: `INTERNET`, `ACCESS_COARSE_LOCATION` and
  `ACCESS_FINE_LOCATION`. The app works without location (national list).
- **WorkManager** (`2.11.2`): periodic refresh every 30 min with network, only for
  countries that already have data and at most 4 provinces in Spain.
- **Continuity:** the last mode (Explore/Location/Route), the Location search
  (text and centre) and the Route origin/destination (text and point) are stored
  in a separate DataStore (`navigation_state`) and restored on launch; a
  restored route recalculates automatically.
- **On open**, if there is no data for the selected country or the last snapshot
  is older than the configured refresh interval, the app refreshes by itself.
  When "Wi-Fi only" is enabled and the device is not on Wi-Fi, it shows a
  warning dialog with "update anyway" / "not now" instead of downloading.

## 7-ter. Settings

- Persisted in **DataStore Preferences** (`SettingsRepository`): refresh interval
  (15/30/60/120 min), "Wi-Fi only", per-country URL and data deletion.
- On save, `WorkManager` is rescheduled with `ExistingPeriodicWorkPolicy.UPDATE`.
- URLs are validated with `PriceEndpoints.normalizeOverride` (only `https://`);
  empty = default value.
- The main screen shows freshness: «Updated X ago» if the source publishes a
  per-station date (FR/PT) or «Downloaded X ago» (ES).
- **First run:** `OnboardingScreen` (welcome + country, coarse-location
  permission, free-software/collaboration note, start). The `onboardingDone`
  flag lives in DataStore; changing the country later in Settings → Data.
- **UI structure:** the top bar holds a segmented selector with three labelled
  tabs (**Explore**, **Location**, **Route**) plus the settings gear; the 38 dp
  capsule uses 3 dp inner padding, the tabs fill its height and the active tab
  is tinted mint. The whole header (selector, search field and fuel bar) sits
  on the same surface colour and forms one block. Place fields are a custom
  40 dp row (BasicTextField inside a rounded Surface) with the icon on the left,
  an internal placeholder and no floating label; Origin and Destination are
  6 dp apart. Explore shows every station in the country with no search
  field and no selected centre. The gear opens Settings;
  in Location, one address search field and the map/list toggle; in Route,
  two fields (origin and destination, both with a my-location button). Origin
  uses the same target icon as the Location field and destination a checkered
  flag, both in neutral colours. The map rejects hand-drawn markers: it
  rasterises the same vector drawables (`ic_origin`, `ic_flag_checkered`) as a
  white icon with a thin dark outline (no badge or circle), so the target/flag
  look identical in the fields and on the map (Location centre, Route origin
  and Route destination). Both
  modes share the same top bar and the same map controls; the layers button is
  tinted while the layer is visible so its state is obvious. The route planner is embedded as the Route
  mode instead of a separate screen. Settings is organised in six sections:
  **Appearance** (language: system + EN/ES/PT/FR via AppCompat; theme:
  system/light/dark), **Stations** (categorised multi-select of up to 4 fuels,
  nearby radius), **Data** (country/source, refresh interval, Wi-Fi only and
  "clear downloaded data"), **Maps** (offline maps, map appearance day/night/automatic/system and a custom style URL),
  **Advanced** (per-country source URLs) and **About**.

## 7-quater. Offline maps (address search)

- Static catalog of **Geofabrik** extracts in `OfflineRegionCatalog`
  (Spanish CCAAs, Portugal and French regions). No servers of our own.
- `OsmRegionInstaller` downloads the `.osm.pbf` by streaming, runs
  `OsmPbfExtractor` (**three passes**: ways → required nodes → centroids) and
  fills the **FTS4** table `osm_places_fts` (`unicode61` with
  `remove_diacritics=2`, `palabra*` prefixes).
- **Only one region installed at a time**: installing another replaces the index.
  The `.pbf` is deleted after extraction; only the indexed places remain.
- The download runs from `OfflineViewModel` with **`HttpURLConnection` in
  streaming mode** (Ktor CIO buffered the response and pushed the heap to the
  256 MB limit, which ended in `OutOfMemoryError`). Progress is 70 % download
  and 30 % extraction, and there is a cancel button. Navigating inside the app
  keeps the download alive; killing the process cancels it (no foreground
  service yet).
- **Search never requires downloading a map.** `CompositeGeocodingRepository`
  tries, in order: (1) the FTS4 index of the installed region, if any;
  (2) the municipalities and addresses of the stations already stored
  (`StationPlaceSearch`, grouped by city with average coordinates); (3) Photon
  (`photon.komoot.io`) when **Settings → Data → Online address search** is on.
  The first layer with results wins, so typing "Madrid" works on first launch
  and the online layer only sends the typed text, never the location.
- Measured with Madrid (82 MB): **133,001 places** (121,146 streets) in **4.5 s**
  and **17 MB** of heap on desktop; on a Pixel 10 Pro the full install
  (download + three passes + FTS4 insert) takes about **5 minutes** with a peak
  heap of **133 MB**.

## 8. Maps

- **MapLibre Native 13.8.0** (`org.maplibre.gl:android-sdk`) with **OpenFreeMap**
  styles (`https://tiles.openfreemap.org/styles/liberty`), online.
- Station markers are **pins** (`SymbolLayer`) with a fuel-pump glyph, tinted in
  three price tiers (cheap / mid / expensive) using the **terciles** (33rd and
  66th percentile) of the selected fuel in the country, so each colour has
  roughly a third of the stations; a legend sits on the map. Up to 2,000
  points, clustered with the count on the cluster (`CircleLayer` + text).
- `ui/map/StationMapView` renders the map (clusters, station bottom sheet) and is used
  from `ui/HomeScreen`, which switches between map and list. Tapping the empty map
  in Location sets the centre and writes the coordinates into the search field,
  exactly like the origin/destination fields in Route. A translucent circle
  with the configured radius is drawn around that centre.
- **Map appearance** is selectable in Settings → Maps: Automatic (day between
  07:00 and 20:00, night otherwise), System (follows the app theme), Day
  (`liberty`) or Night (`dark`). A custom style URL overrides it. With
  Automatic, Home and Route re-check the clock every minute, so the style
  switches at 07:00/20:00 even if the app stays open. The setting avoids
  F-Droid's `TetheredNet` anti-feature.
- Enlarged ambient cache (~500 MB) and a note in the UI: *the map needs a
  connection; prices, search and detours work offline*.
- Floating map controls follow navigation-app conventions: the layers button is
  at the top-right of the map; the zoom +/- pill sits at the bottom-right with
  the my-location button directly below it. The my-location button only moves
  the camera; choosing the search centre or the route endpoints is done from
  the field buttons. The layers button toggles Esri World Imagery as
  a raster layer above the vector basemap (stations and route stay on top) and
  adds the Esri attribution. OpenFreeMap has no satellite style. Compass through
  MapLibre's `UiSettings`.
- Visible attribution as a small clickable Compose label: `© OpenStreetMap ·
  OpenMapTiles` for the vector basemap and `© Esri · OpenStreetMap` in satellite
  mode (opens the OSM copyright). MapLibre's own logo/attribution widget is
  disabled to avoid duplication.
- **Size:** only `arm64-v8a` and `armeabi-v7a` are packaged (`ndk.abiFilters`).
  The release APK comes out at **25 MB** (previously 50 MB with 4 ABIs) and fits
  IzzyOnDroid's 30 MB limit. x86/x86_64 are only used by emulators: if needed,
  they are added locally.

## 9. Routes and detours

- **Embedded BRouter** (MIT) as an internal module, with per-region `.rd5`
  segments downloaded on demand. The user does **not** install an external app.
- Approximating the detour with a straight line is forbidden. A route with **three
  points** (origin → fuel station → destination) is computed and compared with
  the base route.
- Funnel: route bbox → distance to the polyline within the configured corridor
  (1/3/5/10 km, default 5) → one cheapest station per 50 km segment plus the
  cheapest rest, capped at 15/25/40/all (default 40). The first candidates are
  computed first and emitted one by one, so the list fills progressively.
- The maximum detour filter (3/5/10/all, default 5 min) is applied after the
  real local routing. Raw times are cached per origin+destination, so changing
  fuel, radius or the filter does not recalculate them.
- Session cache per `(origin, destination)`: changing filters must not recompute.
- Implementation: `CalculateDetoursUseCase` (domain, pure and tested with a fake
  engine), `BrouterRoutingEngine` (app, serializes calls), `SegmentManager`
  (5°×5° tiles on demand from `brouter.de`) and `NavigatorHandoff`
  (Android chooser for station handoff; explicit OsmAnd/Google Maps/OSM for a
  route with a stop, with the URIs in `NavigationLinks`).
- UI in `ui/route/RouteScreen`, shown as the **Route** mode of the home screen:
  origin and destination are set by tapping the map, the map fills the free
  space while idle (no hint block). Setting origin and destination starts the
  process automatically (no calculate button): missing tiles are downloaded,
  the base route is drawn as a polyline as soon as BRouter computes it (before
  the station detours finish) and a progress bar under the fuel bar shows the
  download percentage or "Calculating detours…". The detours are listed
  with «+X min · Y km»; tapping one offers «Go» or «Route with stop».
- Focusing Search, Origin or Destination shows one white elevated dropdown that
  floats over the map (it does not push the layout). The field keeps rounded top
  corners and the dropdown rounded bottom corners to form a lip; it caps at
  220 dp with internal scroll. The first 48 dp row is **Pick on the map** with a
  primary pin icon, followed by a 0.5 dp divider when suggestions are present.
  Tapping the map or anywhere outside closes it without changing the field. That hides the keyboard and enters a pick mode with a fixed pin at
  the centre of the map, a *Confirm origin/destination* button and an X to
  cancel; the user can pan/zoom freely and only the map centre is used.

## 10. Out of v1

Widget (Glance) and Android Auto. They will be picked up again once the base app
is stable.

## 11. Testing and verification

- Before considering a phase finished: `./gradlew test` and
  `./gradlew :app:assembleDebug`. Before publishing: `./gradlew :app:assembleRelease`
  (R8 enabled; the rules live in `app/proguard-rules.pro`).
- Contract tests with real, trimmed fixtures in
  `core/data-parsers/src/test/resources`: if a source changes shape, the test
  must fail before the app does.
- New parsers: at least one test per country, including the "no data" cases.

## 12. F-Droid and IzzyOnDroid

- Complete `fastlane/metadata/android/<locale>/` (title, short description
  <80, long description, screenshots, changelogs).
- No `usesCleartextTraffic`, no GMS, no blobs in the repo.
- MapLibre may come from Maven Central with its `.so` files (allowed by F-Droid).
- Consider `abiFilters`/splits: IzzyOnDroid rejects APKs >30 MB.
- Declare the third-party URLs and their justification in the F-Droid MR.
- The repository became public on 2026-12-13; F-Droid normally requires six
  months of public development (2027-06-13) unless an exception applies.
- Keep the ready-to-copy F-Droid metadata and inclusion texts privately; the
  public repository documents only build facts and publication steps. The build
  has no `subdir` and uses `Categories: Navigation`.
- The `price-archive` workflow must have run once before the optional archive
  fallback is live.

## 13. Style and languages

- Code, identifiers, KDoc, comments and **documentation** (`README.md`,
  `AGENTS.md`, `docs/`) are in **English**.
- **App languages: EN (default), ES, FR, HR, IT, PT and SL.** `values/` is in
  English (universal fallback) and the translations live in `values-es`,
  `values-fr`, `values-hr`, `values-it`, `values-pt` and `values-sl`. No visible
  text is written in code: always
  `stringResource`.
- Language is selected in **Settings → Appearance**: system default, English,
  Spanish, French, Croatian, Italian, Portuguese or Slovenian. It is applied with
  `AppCompatDelegate.setApplicationLocales` (works on every supported Android
  version) and `android:localeConfig` keeps the system per-app language screen in
  sync. Theme (system/light/dark) is a Compose colour scheme driven by DataStore.
- When adding a new string, all seven translations must be added in the same
  change, even if it is with a `TODO` visible in the review.
- **Brand:** forest `#143624` and mint `#B8EBD0`; night `#0B1912`/`#15281E`.
  Structural surfaces are neutral (white/`#F8FAF9`, `#EFF2F0`); mint is reserved
  for active selections and accents. The adaptive launcher icon ships a
  `monochrome` layer for Android 13+ themed icons.
- **Dynamic colour:** Settings → Appearance shows "System dynamic colours" on
  Android 12+; when enabled, `GasolumTheme(dynamicColor = true)` uses the
  Material You scheme. The preference is stored in DataStore and defaults off.
- No `!!`, no `GlobalScope`, no business logic in Composables.
- Immutable state (`StateFlow`) and one `ViewModel` per screen.

## 14. Phases

See `docs/plan.md`. A phase is not started unless the previous one compiles and
is tested.

## Countries and map mask

- Onboarding downloads the selected countries before showing "Ready", with a
  spinner, retry and a "continue without data" escape. This prevents the first
  Home render from being tapped while the station table is still empty.
- The app supports selecting **one or more** of Spain, France, Portugal, Italy,
  Slovenia and Croatia;
  there is no primary country. At least one must stay selected. Deselecting a
  country keeps its downloaded stations hidden in the database so re-enabling it
  does not download again.
- Queries (`allFor`, nearby filtering) use the selected set. Price tiers are
  computed **per country**, never mixed across borders. Refresh, snapshots and
  WorkManager iterate only the selected countries; adding a country triggers its
  first download.
- Station pins use a white circle with a tinted Material `local_gas_station`
  glyph, coloured by the country's price tier.
- The station sheet is compact: name + favourite heart on the first row (no
  avatar), address and open/closed + schedule below, 20 sp €/l price block on the
  right, distance/detour with a "Directions" button, and a 2-column fuel grid
  with the price aligned right on each row. The selected fuel is highlighted. Favourites are stored as
  `ISO:sourceId` keys in settings. France/Portugal do not publish opening hours,
  so their chip shows "no hours".
- Quick conditions use compact 34 dp segmented groups (radius, detour,
  candidates), 13 sp labels, uniform units in the titles and numbers only in the
  buttons. Fuels and countries live in Settings/the fuel picker. The fuel chip
  shows the first selected fuel plus "+N".
- Advanced source URLs live behind a warning row and open in a full-screen
  dialog, not inline in Settings.
- Settings segmented controls are 34 dp with 13 sp labels. Automatic-backup
  frequency uses a compact dropdown ("Every 7 days"), not a segmented row.
- Settings can be exported/restored as a JSON file (all settings, filters and
  favourites; no price data or offline maps). Automatic backups run on app start
  after a configurable 1/3/7/30-day interval into a folder chosen with SAF.
- Favourites-only and the tri-state opening filter (All / Open / Closed) are
  persisted and apply to Location, Route and Explore. The heart sits next to the
  fuel chip; the opening state lives in the Conditions panel, not in the toolbar.
- The Home toolbar count is a chip that toggles the list ("View list (N)" /
  "View map"); the left toolbar icon is Filters. Next to the fuel chip, a heart
  toggles favourites-only on both map and list, with a snackbar when there are
  no favourites. The list header is a thin "Sort by:" row with a compact
  Price/Distance/Name compact custom segmented control without a check icon,
  so the labels are never clipped. The list is flat rows with dividers:
  name + favourite heart + Directions + open/closed chip, then distance and
  address (country code only for multiple countries); the right side has the
  bold €/unit price and the active fuel below it. Tapping the row opens the sheet.
- Location shows a centered "Search this area" pill when the map is more than
  ~200 m from the selected point (or when nothing is selected). It is hidden in
  Explore and Route.
- The maps shade the supported but unselected countries with a small simplified
  Natural Earth 1:50m GeoJSON (`assets/countries.geojson`, public domain) and
  draw a subtle primary border around the active ones. Attribution lives in
  About.
