package com.leaklens.core.hash;

import java.util.Collection;
import java.util.SplittableRandom;

/**
 * MinHash over pre-hashed 64-bit features. The fraction of equal signature slots is an
 * unbiased estimate of the Jaccard similarity of the underlying feature sets.
 */
public final class MinHasher {

    private final long[] seeds;

    public MinHasher(int numHashes, long seed) {
        if (numHashes <= 0) {
            throw new IllegalArgumentException("numHashes must be positive");
        }
        SplittableRandom rnd = new SplittableRandom(seed);
        this.seeds = new long[numHashes];
        for (int i = 0; i < numHashes; i++) {
            seeds[i] = rnd.nextLong();
        }
    }

    public int size() {
        return seeds.length;
    }

    public long[] signature(Collection<Long> features) {
        long[] sig = new long[seeds.length];
        java.util.Arrays.fill(sig, Long.MAX_VALUE);
        for (long f : features) {
            for (int i = 0; i < seeds.length; i++) {
                long h = Hashing.mix64(f ^ seeds[i]);
                if (Long.compareUnsigned(h, sig[i]) < 0) {
                    sig[i] = h;
                }
            }
        }
        return sig;
    }

    public static double estimateJaccard(long[] a, long[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("signature length mismatch");
        }
        int eq = 0;
        for (int i = 0; i < a.length; i++) {
            if (a[i] == b[i]) {
                eq++;
            }
        }
        return (double) eq / a.length;
    }
}
