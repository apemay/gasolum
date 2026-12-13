/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.spike;

import org.openstreetmap.osmosis.osmbinary.Fileformat;
import org.openstreetmap.osmosis.osmbinary.Osmformat;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.InflaterInputStream;

/**
 * Phase 0 spike: measures street/municipality extraction from an .osm.pbf
 * with a minimal PBF reader (osmosis-osm-binary) and a long->long coordinate
 * map. It is used to size the second pass of the offline search.
 */
public final class PbfSpike {

    private static final long[] EMPTY = new long[0];

    private static long[] keys = new long[1 << 21];
    private static long[] values = new long[1 << 21];
    private static int size;
    private static int mask = keys.length - 1;

    private static long nodes;
    private static long ways;
    private static long highwayWays;
    private static long namedWays;
    private static long placeNodes;
    private static long addrNodes;
    private static final Map<String, Integer> sampleCities = new HashMap<>();

    public static void main(String[] args) throws Exception {
        File file = new File(args[0]);
        System.out.println("pbf=" + file.getAbsolutePath() + " (" + file.length() / (1024 * 1024) + " MB)");

        long t0 = System.nanoTime();
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            while (true) {
                int headerLength;
                try {
                    headerLength = readBigEndianInt(in);
                } catch (EOFException eof) {
                    break;
                }
                byte[] headerBytes = in.readNBytes(headerLength);
                Fileformat.BlobHeader header = Fileformat.BlobHeader.parseFrom(headerBytes);
                byte[] blobBytes = in.readNBytes(header.getDatasize());
                Fileformat.Blob blob = Fileformat.Blob.parseFrom(blobBytes);
                if (!"OSMData".equals(header.getType())) {
                    continue;
                }
                byte[] data;
                if (blob.hasRaw()) {
                    data = blob.getRaw().toByteArray();
                } else if (blob.hasZlibData()) {
                    try (InputStream z = new InflaterInputStream(blob.getZlibData().newInput())) {
                        data = z.readAllBytes();
                    }
                } else {
                    continue;
                }
                processBlock(Osmformat.PrimitiveBlock.parseFrom(data));
            }
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;

        System.out.println("nodes=" + nodes + " ways=" + ways);
        System.out.println("ways with highway=" + highwayWays);
        System.out.println("ways with highway + name=" + namedWays);
        System.out.println("place nodes=" + placeNodes + " addr nodes=" + addrNodes);
        System.out.println("coordinate map=" + size + " entries");
        System.out.println("time=" + ms + " ms");
        System.gc();
        Runtime rt = Runtime.getRuntime();
        System.out.println("heap used=" + (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024) + " MB");
        System.out.println("place sample=" + sampleCities.keySet().stream().limit(8).toList());
    }

    private static void processBlock(Osmformat.PrimitiveBlock block) {
        int granularity = block.getGranularity();
        long latOffset = block.getLatOffset();
        long lonOffset = block.getLonOffset();
        Osmformat.StringTable strings = block.getStringtable();

        for (Osmformat.PrimitiveGroup group : block.getPrimitivegroupList()) {
            if (group.getDense().getIdCount() > 0) {
                Osmformat.DenseNodes dense = group.getDense();
                long id = 0;
                long lat = 0;
                long lon = 0;
                int keyIndex = 0;
                for (int i = 0; i < dense.getIdCount(); i++) {
                    id += dense.getId(i);
                    lat += dense.getLat(i);
                    lon += dense.getLon(i);
                    nodes++;
                    int glat = (int) (1e-7 * (latOffset + granularity * lat));
                    int glon = (int) (1e-7 * (lonOffset + granularity * lon));
                    put(id, ((long) glat << 32) | (glon & 0xffffffffL));

                    if (dense.getKeysValsCount() > 0) {
                        while (keyIndex < dense.getKeysValsCount() && dense.getKeysVals(keyIndex) != 0) {
                            int key = dense.getKeysVals(keyIndex++);
                            int value = dense.getKeysVals(keyIndex++);
                            String k = str(strings, key);
                            if ("place".equals(k)) {
                                placeNodes++;
                                String v = str(strings, value);
                                sampleCities.merge(v, 1, Integer::sum);
                            } else if ("addr:housenumber".equals(k)) {
                                addrNodes++;
                            }
                        }
                        keyIndex++;
                    }
                }
            }

            for (Osmformat.Node node : group.getNodesList()) {
                nodes++;
                double lat = 1e-9 * (latOffset + granularity * node.getLat());
                double lon = 1e-9 * (lonOffset + granularity * node.getLon());
                put(node.getId(), (((long) (lat * 1e7)) << 32) | ((long) (lon * 1e7) & 0xffffffffL));
                boolean place = false;
                for (int i = 0; i < node.getKeysCount(); i++) {
                    String k = str(strings, node.getKeys(i));
                    if ("place".equals(k)) {
                        place = true;
                        sampleCities.merge(str(strings, node.getVals(i)), 1, Integer::sum);
                    }
                }
                if (place) {
                    placeNodes++;
                }
            }

            for (Osmformat.Way way : group.getWaysList()) {
                ways++;
                boolean highway = false;
                boolean name = false;
                String lastKey = null;
                int i = 0;
                int n = way.getKeysCount();
                while (i < n) {
                    String k = str(strings, way.getKeys(i));
                    if ("highway".equals(k)) {
                        highway = true;
                    } else if ("name".equals(k)) {
                        name = true;
                    } else if ("addr:housenumber".equals(k)) {
                        addrNodes++;
                    }
                    i++;
                }
                if (highway) {
                    highwayWays++;
                    if (name) {
                        namedWays++;
                        long ref = 0;
                        int count = 0;
                        double latSum = 0;
                        double lonSum = 0;
                        int refs = way.getRefsCount();
                        for (int r = 0; r < refs; r++) {
                            ref += way.getRefs(r);
                            long packed = get(ref);
                            if (packed != 0) {
                                latSum += (double) (packed >> 32) / 1e7;
                                lonSum += (double) ((int) packed) / 1e7;
                                count++;
                            }
                        }
                        if (count > 0) {
                            // centroid ready to be inserted into FTS
                        }
                    }
                }
            }
        }
    }

    private static String str(Osmformat.StringTable table, int index) {
        return table.getS(index).toStringUtf8();
    }

    private static void put(long key, long value) {
        int idx = (int) ((key * 0x9E3779B97F4A7C15L) >>> 40) & mask;
        while (keys[idx] != 0) {
            if (keys[idx] == key) {
                values[idx] = value;
                return;
            }
            idx = (idx + 1) & mask;
        }
        keys[idx] = key;
        values[idx] = value;
        size++;
        if (size * 2 > keys.length) {
            grow();
        }
    }

    private static long get(long key) {
        int idx = (int) ((key * 0x9E3779B97F4A7C15L) >>> 40) & mask;
        while (keys[idx] != 0) {
            if (keys[idx] == key) {
                return values[idx];
            }
            idx = (idx + 1) & mask;
        }
        return 0;
    }

    private static void grow() {
        long[] oldKeys = keys;
        long[] oldValues = values;
        keys = new long[oldKeys.length * 2];
        values = new long[oldValues.length * 2];
        mask = keys.length - 1;
        size = 0;
        for (int i = 0; i < oldKeys.length; i++) {
            if (oldKeys[i] != 0) {
                put(oldKeys[i], oldValues[i]);
            }
        }
    }

    private static int readBigEndianInt(DataInputStream in) throws IOException {
        int b1 = in.read();
        if (b1 < 0) throw new EOFException();
        return (b1 << 24) | (in.readUnsignedByte() << 16) | (in.readUnsignedByte() << 8) | in.readUnsignedByte();
    }
}
