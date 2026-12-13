# Routing spike (phase 0)

**Date:** 2026-12-12 · **Status:** routing measured on the JVM; the same
measurement on mobile and street extraction are still pending.

## What has been set up

- `thirdparty/brouter/`: **BRouter v1.7.10** (MIT) code copied without
  modifications, in five source sets (`util`, `codec`, `expressions`,
  `mapaccess`, `core`) and compiled to Java 11 inside the project. 101 files,
  **320 KB** jar.
- `car-fast.brf` and `car-eco.brf` profiles + `lookups.dat` packaged in
  `src/main/resources/profiles2` (downloaded from brouter.de).
- `tools/spike/`: development tool (not included in the APK) that runs a base
  route and 40 detours with the real `W5_N40.rd5` segment (88 MB, Madrid).

None of this adds external dependencies: BRouter is pure Java, without AWT,
without `java.nio.file` and without references to Android.

## How to reproduce it

```sh
# 1. Download the segment for the area (88 MB)
curl -o segments/W5_N40.rd5 https://brouter.de/brouter/segments4/W5_N40.rd5

# 2. Run the spike
./gradlew :tools:spike:run -Pspike.segmentDir=$PWD/segments
```

## Results (desktop JVM, 24 cores, JDK 21)

| Measurement | Value |
|---|---|
| Base route Madrid → Guadalajara (66.7 km) | **753 ms** the first time (includes loading the segment) |
| Base route warm | **445 ms** |
| 40 sequential detours | **24.2 s** (≈ 600 ms per query) |
| 40 parallel detours (12 threads) | **2.9 s** (worst query 1.56 s) |
| Parallelism speedup | **8.3×** |
| Heap used during the whole spike | **≈ 4 MB** (segments go through the OS page cache) |

Interpretation:

- BRouter **does not load the map into heap**: it reads the `.rd5` on demand.
  That is what allows 88 MB of segment not to consume app RAM.
- The per-query cost on desktop is high (≈ 0.6 s) compared with a precompiled
  engine, but parallelism absorbs it. On a mid-range phone (8 cores) you have to
  wait **5–10 s** for 40 detours.
- **Design decision:** lower the funnel from 40 to **20 candidates** if the phone
  cannot keep up; the difference in results is small and the time is halved. The
  number will be configurable in the use case.

## Limits of this measurement

- It is a desktop JVM with 24 cores; it **does not replace** the test on the
  author's phone. The phone numbers are the last gate of phase 0.
- The segment is 5°×5°: the tile covers from 5 °W to 0 °E and from 40 °N to
  45 °N. A route leaving the tile (e.g. Toledo, 39.86 °N) **fails**: this is
  exactly the inter-region routing problem that must be solved in phase 3 by
  deciding which tiles the user downloads.
- The mobile measurement is missing (the JVM one is a lower bound).

## Street extraction (same session)

`tools/spike/PbfSpike` reads the `.osm.pbf` with `osmosis-osm-binary` and extracts
nodes, *ways* with `highway` and names, `place` and `addr:housenumber`.

| Measurement (Madrid, 82 MB) | Value |
|---|---|
| Nodes | 8,849,386 |
| Ways | 1,357,211 |
| Ways with `highway` | 401,135 |
| Ways with `highway` + `name` | **121,146** (candidate streets) |
| `place` nodes | 11,859 |
| `addr:housenumber` nodes | 239,582 |
| Time for one pass | **1.94 s** |
| Heap with the full coordinate map | **523 MB** |

Conclusion: parsing is fast, but **keeping the coordinates of every node in heap
is not viable on mobile** (523 MB for Madrid alone; Andalusia would be double).
The correct design is **three passes**:

1. Read only *ways* and record the required node `id`s (named streets,
   `place`, `addr`).
2. Read only nodes and store coordinates only for the recorded `id`s
   (~1.2 M in Madrid → ~20 MB).
3. Read *ways* again and compute the centroid of each street.

Estimated cost on mobile: 3–4× the desktop time (≈ 6–10 s per average region),
acceptable inside the download `Worker`.

## Consequences for the product

1. **Embedded BRouter** is confirmed as the engine: it compiles, routes and does
   not bloat memory. GraphHopper is discarded because of the documented Android
   blockers.
2. The app will have to **manage segment tiles** (not administrative regions):
   the user picks an area and the necessary `.rd5` are downloaded, with their
   size and date visible.
3. Detour computation runs with `Dispatchers.Default` limited to `cores/2`, with
   a per-query timeout and a session cache.
