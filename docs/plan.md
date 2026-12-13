# Development plan

Every phase ends with `./gradlew test` and `./gradlew :app:assembleDebug`
passing, and with the author reviewing the working tree before committing. A phase
is not started until the previous one is closed.

## Phase 0 — Risk spike ✅ (measured on the JVM; the mobile test is still pending)

Results in [`routing-spike.md`](routing-spike.md): embedded BRouter compiles and
routes (66.7 km in 445 ms warm, 40 detours in 2.9 s with 12 threads, 4 MB of
heap) and Madrid street extraction takes 1.94 s with 121,146 candidate streets.

Original goal: decide with data whether the embedded routing engine is viable.

- Compile `brouter-core` (v1.7.10, MIT) as an internal module and calculate a
  Madrid → Toledo route with `.rd5` segments.
- Measure: segment load time, RAM, on-disk size, latency of 40
  origin→station→destination routes in parallel.
- Extract street names from the `.osm.pbf` with `osmosis-osm-binary` (second
  pass) and measure rows/time for Andalusia.
- Success criterion: < 2 GB RAM, 40 detours < 5 s, correct street search with
  accents.

**Output:** a note in `docs/routing-spike.md` with real numbers and the decision.

## Phase 1 — Skeleton (this delivery)

- Gradle 9.9.4 + AGP 9.5.3 + JDK 21, version catalog pinned.
- `:core:domain` (models, prices in thousandths, freshness) with tests.
- `:core:data-parsers` (ES/FR/PT fuel mapping) with tests.
- `:app` with Compose, Koin and a provisional screen.
- `AGENTS.md`, `LICENSE`, `README`, minimal `fastlane`, `.gitignore`.

## Phase 2 — Prices (core of the product)

Done:

- ✅ ES parser (MITECO JSON), FR (ZIP + ISO-8859-1 XML) and PT (DGEG JSON with a
  station/fuel pivot), with real fixtures and 13 tests.
- ✅ `PriceEndpoints` with default URLs and user overrides.
- ✅ i18n ES/EN/PT/FR + `localesConfig`.

Also done:

- ✅ Room (`stations`, `prices`, `source_snapshots`), repository and snapshots.
- ✅ HTTP client with `If-Modified-Since`/304 (FR), pagination (PT), filter by
  province (ES), `User-Agent` and URL overrides.
- ✅ `RefreshPricesUseCase` + main screen with refresh button and list sorted by
  price (full vertical, still without GPS).

Also done:

- ✅ Location with `LocationManager`, permissions and "nearby" list with radius.
- ✅ Country (ES/FR/PT), fuel (diesel/95) and radius selectors.
- ✅ Refresh by nearby provinces (max. 4) and `WorkManager` every 30 min.

Also done:

- ✅ Settings (DataStore): interval, Wi-Fi only, URLs per country and data
  deletion.
- ✅ Freshness notice on the main screen.
- ✅ Settings screen with URL validation and worker rescheduling.

Also done (phase 5):

- ✅ Geofabrik catalog, `.osm.pbf` download, three-pass extractor and FTS4
  search with accents; "Offline maps" screen and in-route search.
- ✅ Verified with Madrid: 133,001 places in 4.5 s and 17 MB of heap.

Also done (phase 4):

- ✅ `CalculateDetoursUseCase` (funnel + parallel routes + session cache) with
  tests, `NavigationLinks` with tests, embedded BRouter engine, `.rd5` segment
  manager and handoff to navigation apps.
- ✅ Route screen: origin/destination by tapping the map, tile download with
  progress, detour list and "Go" / "Route with stop" dialog.
- ✅ ABIs limited to ARM: 25 MB release APK (previously 50 MB).

Also done (phase 3, partial):

- ✅ MapLibre + OpenFreeMap map with markers, clustering, tap dialog, centering
  on the location, attribution and style configurable in Settings.

Pending:

- Offline: download several regions at once, house numbers
  (`addr:housenumber`) and a foreground worker with a notification.
- Polish routing: cancel tile downloads, save recent routes and optionally a
  local many-to-many matrix over BRouter's graph.
- A dedicated favourites view (the heart filter already exists).
- Widget (Glance), Android Auto, accessibility audit.
- Phase 6: version/tag, localized screenshots, F-Droid MR and signing review.

## Phase 3 — Map

- MapLibre + configurable OpenFreeMap style, enlarged ambient cache.
- Filling station markers and point selection.
- Visible attribution and connection notice.

## Phase 4 — Routes and detours

- `:thirdparty:brouter` module (vendored under MIT) + segments per region.
- `CalculateDetoursUseCase` (geometric funnel + parallel calculation + cache).
- Origin→Destination screen, station selection and handoff to navigation apps.

## Phase 5 — Real offline

- Geofabrik catalog per region, download, import and street extraction.
- FTS4 search with accents and prefixes.
- Storage management (size per region, deletion).

## Phase 6 — Publishing

- Full fastlane (4 languages, screenshots, changelogs).
- `fdroid lint`, MR to fdroiddata, signed APK, Obtainium.
- Widget and Android Auto (if the MVP is stable and has users).


## Backlog

- **Cluster colour by average price.** Tint each cluster with the average tier
  of the stations it groups so the zoomed-out map still says something. Needs
  cluster properties in `GeoJsonOptions` (`withClusterProperties`) and a
  `step`/`match` expression on the cluster colour.
- Province-by-location for the first Spanish refresh (≈1 MB instead of the
  12 MB national dump).
- Parallelise the three PBF passes to cut the offline indexing time.
