# Architecture decisions (ADR)

Brief record of the decisions taken before writing code, with the reason and
the evidence. The full technical review is in the agent's workspace
(`dsh/review/01-revision-especificacion.md`), outside the repository.

## ADR-001 — Identity, branches and commits

- `applicationId` = `io.github.apemay.gasolum`; private repository until MVP.
- `develop` is the working branch; `main` only stable versions.
- **Agents neither commit nor publish**: the author reviews and confirms each
  phase.

## ADR-002 — AGP 9 toolchain

- **AGP 9.5.3 + Gradle 9.9.4 + JDK 21 + compileSdk 36 + Kotlin 2.5.0**.
- Reason: Gradle 9.9.4 is the current stable version (the 9.6 that AGP asks for
  does not exist as a published release). AGP 9 ships integrated Kotlin 2.2.10,
  but that version cannot read the 2.4 metadata of the current kotlinx libraries
  (kotlinx-serialization 1.13 pulls in stdlib 2.4.10), so
  `android.newDsl=false` + `android.builtInKotlin=false` are enabled and the
  Kotlin 2.5.0 plugin is applied. It is the compatibility path that AGP itself
  documents.
- Consequence: the newest AndroidX (core-ktx 1.19, Compose BOM 2026.x, Ktor
  with OkHttp 5.5) require compileSdk 37 → versions compatible with 36 are
  pinned. Moving to 37 will be a task of its own with a verified build.

## ADR-003 — BRouter instead of GraphHopper

- **Decision:** embed `brouter-core` (MIT, v1.7.10) as an internal module and
  download `.rd5` segments per region. The user does not install another app.
- Reason: `graphhopper-core` 11.1 **does not start on Android** without patching
  (verified in the code): it uses `javax.lang.model.SourceVersion`, a Java 19
  `VarHandle` and Janino to compile the *CustomModel* at runtime; besides,
  importing the real extracts (86 MB Madrid … 535 MB Rhône-Alpes) is unfeasible
  on mobile.
- Consequence: the "graph import" disappears; the cost moves to downloading
  segments. Street extraction for FTS is done with `osmosis-osm-binary` on the
  `.osm.pbf` (second pass).
- Risk: the `.rd5` are served from brouter.de (third party). There must be a
  segment origin setting and a clear message if they are not available.

## ADR-004 — Online maps with cache

- **Decision:** MapLibre + OpenFreeMap styles, online, with an enlarged ambient
  cache and a configurable style URL. No PMTiles in v1.
- Reason: OpenFreeMap's ToS only allows offline downloads of ≤3,000 tiles and
  ≤50 MB; an offline map per region would require generating PMTiles in CI
  (which the author does not want to maintain) or a PMTiles writer on the device.
- Consequence: the visual map needs network; prices, search and detours do not.
  The UI must say so unambiguously.

## ADR-005 — FTS4, not FTS5

- **Decision:** Room's `@Fts4` with `tokenizerArgs = ["unicode61",
  "remove_diacritics=2"]` and prefixes.
- Reason: Room 2.8.5 only exposes `@Fts3` and `@Fts4` (verified in
  `room-common-jvm`); there is no `@Fts5`. FTS4 covers accent-insensitive search
  and prefixes, which is what is needed.

## ADR-006 — Price refresh per source

- **Spain:** no `ETag`/`Last-Modified` and `HEAD` 405 → 304 can **never** be
  used. It is downloaded **per province/CCAA** (≈0.3–1 MB) and refreshed at most
  every 30 min (6 h on mobile data).
- **France:** `If-Modified-Since` + 304 (the ZIP carries `Last-Modified`).
- **Portugal:** internal API with no validators; it is refreshed with the
  configured interval and marked as an unofficial source.
- The UI distinguishes "Updated" (FR/PT, per-station date) from "Downloaded" (ES,
  global date only).

## ADR-007 — Scope of v1

- In: ES/FR/PT prices, nearby, map, handoff to navigation apps, on-device routes
  and detours.
- Out: widget (Glance) and Android Auto. They are resumed after the MVP.

## ADR-008 — Money in integers

- Prices in **thousandths of a euro** (`Int`). Reason: compare and sort without
  floating-point errors and without depending on each source's format.

## ADR-010 — Configurable source URLs

- **Decision:** each country has a default endpoint and the user can override it
  in Advanced settings (`https://` mandatory, empty = default, placeholders
  `{provinceId}`, `{page}`, `{pageSize}`).
- Reason: Spain has already changed domain once, Portugal is an internal API with
  no contract, and F-Droid values that the service is not hard-wired
  (`TetheredNet` anti-feature).
- Consequence: the parsers receive the URL already resolved; the app never builds
  URLs by hand outside `PriceEndpoints`.

## ADR-011 — Internationalization

- **Decision:** Android resources with **English by default** (`values/`) and
  translations in `values-es`, `values-pt` and `values-fr`; `locales_config.xml`
  for the per-app language selector on Android 13+.
- Reason: it is the native mechanism, dependency-free, compatible with F-Droid
  and with the fastlane metadata per language. Compose Resources is discarded:
  it adds its own runtime with no advantage for an Android-only app.
- Consequence: no texts in the code; a new string implies its four translations
  in the same change.

## ADR-012 — Persistence and HTTP client

- **Room 2.8.5 with KSP2** (2.3.15) in `:app`: entities `stations`, `prices` and
  `source_snapshots`; prices as integers and dates as epoch millis.
- **CIO HTTP engine**, not OkHttp: `ktor-client-okhttp` 3.6.2 pulls in OkHttp
  5.5.1, which requires compileSdk 37. CIO is pure Kotlin and avoids that tie.
- **Refresh:** `RefreshPricesUseCase` checks the snapshot (ETag/Last-Modified),
  downloads, replaces the whole country or only the requested provinces, and
  stores the snapshot. Spain with no regions downloads the national dump (only on
  the first load or on explicit request).

## ADR-013 — Location and background refresh

- **Location:** native `LocationManager` (last known + `getCurrentLocation`
  API 30+ with timeout). No Play Services.
- **Refresh:** periodic `WorkManager` every 30 min (system minimum 15) with a
  network constraint; only countries already downloaded and at most 4 provinces
  in Spain so as not to fire 52 requests.
- **Without GPS** the list shows all the stations in the country sorted by price:
  the app is usable from the first launch and never downloads the national dump
  automatically.

## ADR-014 — Settings with DataStore

- **Decision:** `DataStore Preferences` for interval, "Wi-Fi only", URLs and data
  deletion; the repository exposes a `Flow<AppSettings>`.
- Reason: no database for 5 keys, reactive and lock-free; Room is reserved for
  the stations.
- Consequence: `HttpPriceSource` receives an overrides provider (it reads the
  settings on each download), and saving reschedules the `WorkManager`.

## ADR-015 — Map with MapLibre + OpenFreeMap

- **Decision:** `org.maplibre.gl:android-sdk` 13.8.0 with OpenFreeMap's `liberty`
  style, URL configurable in Settings; markers with `CircleLayer`.
- Reason: F-Droid accepts MapLibre with its binaries (NeoStumbler precedent) and
  OpenFreeMap requires no key or own server.
- Consequence: the map needs network (the ambient cache helps but does not
  guarantee offline) and the universal APK grows to ~64 MB; ABI splits are a
  pending task before publishing.

## ADR-016 — BRouter integration in the app

- **Decision:** `:thirdparty:brouter` compiled to Java 11 and used from
  `BrouterRoutingEngine`; profiles (`car-fast.brf` + `lookups.dat`) copied from
  assets to `filesDir` on first use; `.rd5` segments downloaded on demand to
  `filesDir/segments`.
- **Serialization:** engine calls go under a `Mutex` because BRouter shares
  internal caches; the real parallelism comes from the use case with a semaphore
  (`cores/2`).
- **Tiles, not regions:** the user downloads 5°×5° grids (`W5_N40`…), which is how
  BRouter publishes the data.
- **ABIs:** only `arm64-v8a` and `armeabi-v7a`; x86 is used only by emulators and
  quadrupled the APK size (50 MB → 24 MB).

## ADR-017 — Street extraction and offline search

- **Decision:** own extractor in `:core:osm` (pure Kotlin) with
  `osmosis-osm-binary`, three passes over the `.pbf`, and an **FTS4** index in
  Room.
- Reason: storing all the coordinates of a `.pbf` costs ~523 MB in Madrid; with
  three passes the peak drops to ~17 MB. FTS4 because Room does not support FTS5.
- **One region at a time:** the `.pbf` files and the indexes are large and the
  product does not need two simultaneous regions; it can be extended later with a
  `region_id` per place.
- **No house numbers in v1:** `addr:housenumber` will be indexed once street
  search is validated on real devices.

## ADR-009 — Tests

- JUnit 5 in `:core:*` (pure Kotlin). In `:app`, JUnit 4 + `kotlin.test` will be
  used to avoid the JUnit 5 plugin on Android.
