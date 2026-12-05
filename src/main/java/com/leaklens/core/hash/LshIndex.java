package com.leaklens.core.hash;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Locality-sensitive hashing over MinHash signatures using the banding technique.
 * With b bands of r rows, a pair with Jaccard s becomes a candidate with probability
 * 1 - (1 - s^r)^b; the S-curve threshold is roughly (1/b)^(1/r).
 */
public final class LshIndex<K> {

    private final int bands;
    private final int rows;
    private final List<Map<Long, Set<K>>> buckets;

    public LshIndex(int bands, int rows) {
        this.bands = bands;
        this.rows = rows;
        this.buckets = new java.util.ArrayList<>(bands);
        for (int i = 0; i < bands; i++) {
            buckets.add(new ConcurrentHashMap<>());
        }
    }

    public double threshold() {
        return Math.pow(1.0 / bands, 1.0 / rows);
    }

    public void add(K key, long[] signature) {
        check(signature);
        for (int b = 0; b < bands; b++) {
            buckets.get(b).computeIfAbsent(bandHash(signature, b), x -> ConcurrentHashMap.newKeySet()).add(key);
        }
    }

    public Set<K> candidates(long[] signature) {
        check(signature);
        Set<K> out = new HashSet<>();
        for (int b = 0; b < bands; b++) {
            Set<K> hit = buckets.get(b).get(bandHash(signature, b));
            if (hit != null) {
                out.addAll(hit);
            }
        }
        return out;
    }

    public void clear() {
        buckets.forEach(Map::clear);
    }

    private long bandHash(long[] sig, int band) {
        long h = band * 0x9E3779B97F4A7C15L;
        for (int r = 0; r < rows; r++) {
            h = Hashing.mix64(h ^ sig[band * rows + r]);
        }
        return h;
    }

    private void check(long[] signature) {
        if (signature.length < bands * rows) {
            throw new IllegalArgumentException("signature shorter than bands*rows");
        }
    }
}
