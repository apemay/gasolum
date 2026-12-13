/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.spike;

import btools.router.OsmNodeNamed;
import btools.router.OsmTrack;
import btools.router.RoutingContext;
import btools.router.RoutingEngine;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Phase 0 spike: measures segment loading, the base route and 40 detours
 * (origin -> station -> destination) in parallel. The timings come from a
 * desktop JVM; they serve as a lower bound for what a phone will do.
 */
public final class RoutingSpike {

    private static final double MADRID_LON = -3.7038;
    private static final double MADRID_LAT = 40.4168;
    // Destination inside the same 5x5 tile (W5_N40) as Madrid.
    private static final double TARGET_LON = -3.1618;
    private static final double TARGET_LAT = 40.6294;

    public static void main(String[] args) throws Exception {
        File segmentDir = new File(args[0]);
        File profileDir = new File(args[1]);
        String profile = args[2];

        System.out.println("segmentDir=" + segmentDir.getAbsolutePath());
        System.out.println("profileDir=" + profileDir.getAbsolutePath());
        System.out.println("profile=" + profile);
        System.out.println("cores=" + Runtime.getRuntime().availableProcessors());
        System.out.println("maxHeapMB=" + Runtime.getRuntime().maxMemory() / (1024 * 1024));

        long t0 = System.nanoTime();
        OsmTrack base = route(segmentDir, profileDir, profile, List.of(
            point(MADRID_LON, MADRID_LAT, "madrid"),
            point(TARGET_LON, TARGET_LAT, "guadalajara")
        ));
        long coldMs = (System.nanoTime() - t0) / 1_000_000;

        if (base == null || base.distance == 0) {
            System.out.println("FAILED: base route returned no valid result");
            return;
        }
        Locale.setDefault(Locale.ROOT);
        System.out.printf(
            "base route: %.1f km, %d s, factor=%.2f, first call (load included)=%d ms%n",
            base.distance / 1000.0, base.getTotalSeconds(),
            base.getTotalSeconds() / (base.distance / 1000.0 / 90.0), coldMs
        );

        // Warm-up: the second route already has the segments loaded.
        long t1 = System.nanoTime();
        route(segmentDir, profileDir, profile, List.of(
            point(MADRID_LON, MADRID_LAT, "madrid"),
            point(TARGET_LON, TARGET_LAT, "guadalajara")
        ));
        long warmMs = (System.nanoTime() - t1) / 1_000_000;
        System.out.println("warm base route=" + warmMs + " ms");

        List<OsmNodeNamed> stations = stationsAlongRoute(40);
        int sequentialMs = 0;
        for (OsmNodeNamed s : stations) {
            long ts = System.nanoTime();
            route(segmentDir, profileDir, profile, List.of(
                point(MADRID_LON, MADRID_LAT, "madrid"),
                s,
                point(TARGET_LON, TARGET_LAT, "guadalajara")
            ));
            sequentialMs += (int) ((System.nanoTime() - ts) / 1_000_000);
        }
        System.out.println("40 sequential detours=" + sequentialMs + " ms");

        int threads = Math.max(2, Runtime.getRuntime().availableProcessors() / 2);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        long tp = System.nanoTime();
        List<Future<Long>> futures = new ArrayList<>();
        for (OsmNodeNamed s : stations) {
            futures.add(pool.submit((Callable<Long>) () -> {
                long ts = System.nanoTime();
                route(segmentDir, profileDir, profile, List.of(
                    point(MADRID_LON, MADRID_LAT, "madrid"),
                    s,
                    point(TARGET_LON, TARGET_LAT, "guadalajara")
                ));
                return (System.nanoTime() - ts) / 1_000_000;
            }));
        }
        long max = 0;
        for (Future<Long> f : futures) {
            max = Math.max(max, f.get());
        }
        long parallelMs = (System.nanoTime() - tp) / 1_000_000;
        pool.shutdown();
        System.out.printf(
            "40 parallel detours (%d threads)=%d ms (worst query=%d ms)%n",
            threads, parallelMs, max
        );

        System.gc();
        Runtime rt = Runtime.getRuntime();
        System.out.println("heap used after spike=" +
            (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024) + " MB");
    }

    private static OsmTrack route(File segmentDir, File profileDir, String profile,
                                  List<OsmNodeNamed> waypoints) {
        RoutingContext rc = new RoutingContext();
        rc.localFunction = new File(profileDir, profile + ".brf").getAbsolutePath();
        rc.rawTrackPath = null;
        rc.keyValues = new HashMap<>();
        RoutingEngine engine = new RoutingEngine(null, null, segmentDir, waypoints, rc);
        engine.quite = true;
        engine.doRun(0);
        return engine.getFoundTrack();
    }

    private static OsmNodeNamed point(double lon, double lat, String name) {
        OsmNodeNamed n = new OsmNodeNamed();
        n.ilon = (int) ((lon + 180.0) * 1_000_000.0 + 0.5);
        n.ilat = (int) ((lat + 90.0) * 1_000_000.0 + 0.5);
        n.name = name;
        return n;
    }

    /** 40 points around the Madrid-Toledo corridor, as the funnel would do. */
    private static List<OsmNodeNamed> stationsAlongRoute(int count) {
        Random random = new Random(42);
        List<OsmNodeNamed> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double t = 0.15 + 0.7 * (i / (double) count);
            double lon = MADRID_LON + (TARGET_LON - MADRID_LON) * t;
            double lat = MADRID_LAT + (TARGET_LAT - MADRID_LAT) * t;
            // perpendicular offset of up to ~8 km
            double offset = (random.nextDouble() - 0.5) * 0.14;
            result.add(point(lon + offset, lat + offset * 0.5, "station-" + i));
        }
        return result;
    }
}
