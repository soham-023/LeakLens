package com.leaklens.core.hash;

import java.util.Map;

/** 64-bit SimHash (Charikar) over weighted pre-hashed features. */
public final class SimHasher {

    private SimHasher() {
    }

    public static long simhash(Map<Long, Integer> weightedFeatures) {
        int[] v = new int[64];
        for (Map.Entry<Long, Integer> e : weightedFeatures.entrySet()) {
            long h = Hashing.mix64(e.getKey());
            int w = e.getValue();
            for (int i = 0; i < 64; i++) {
                v[i] += ((h >>> i) & 1L) == 1L ? w : -w;
            }
        }
        long out = 0;
        for (int i = 0; i < 64; i++) {
            if (v[i] > 0) {
                out |= 1L << i;
            }
        }
        return out;
    }

    public static int hamming(long a, long b) {
        return Long.bitCount(a ^ b);
    }

    /** 1.0 for identical fingerprints, ~0.5 for unrelated ones. */
    public static double similarity(long a, long b) {
        return 1.0 - hamming(a, b) / 64.0;
    }
}
