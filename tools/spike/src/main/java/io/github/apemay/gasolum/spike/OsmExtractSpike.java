/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.spike;

import io.github.apemay.gasolum.core.osm.ExtractionProgress;
import io.github.apemay.gasolum.core.osm.OsmPbfExtractor;
import io.github.apemay.gasolum.core.osm.OsmPlace;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Measures the real street extractor on an .osm.pbf. */
public final class OsmExtractSpike {

    public static void main(String[] args) {
        File file = new File(args[0]);
        System.out.println("pbf=" + file.getAbsolutePath() + " (" + file.length() / (1024 * 1024) + " MB)");

        long start = System.nanoTime();
        List<OsmPlace> places = new OsmPbfExtractor().extract(file, p -> {
            print(p);
            return kotlin.Unit.INSTANCE;
        });
        long ms = (System.nanoTime() - start) / 1_000_000;

        Map<String, Long> byKind = places.stream()
            .collect(Collectors.groupingBy(p -> p.getKind().name(), Collectors.counting()));
        System.out.println("places=" + places.size());
        System.out.println("by kind=" + byKind);
        System.out.println("time=" + ms + " ms");
        System.gc();
        Runtime rt = Runtime.getRuntime();
        System.out.println("heap used=" + (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024) + " MB");
        places.stream().filter(p -> p.getName().contains("Alcal")).limit(5)
            .forEach(p -> System.out.println("  sample: " + p.getName() + " (" + p.getKind() + ") "
                + p.getLatitude() + "," + p.getLongitude()));
    }

    private static void print(ExtractionProgress progress) {
        System.out.println("phase " + progress.getPhase() + "/" + progress.getPhases()
            + " ways=" + progress.getProcessedWays() + " places=" + progress.getPlacesFound());
    }
}
