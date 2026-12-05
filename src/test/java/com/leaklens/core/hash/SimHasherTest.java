package com.leaklens.core.hash;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SimHasherTest {

    private static Map<Long, Integer> features(int from, int to) {
        Map<Long, Integer> m = new HashMap<>();
        for (int i = from; i < to; i++) {
            m.put(Hashing.hash64("f" + i), 1);
        }
        return m;
    }

    @Test
    void identicalInputsHaveZeroDistance() {
        assertThat(SimHasher.hamming(SimHasher.simhash(features(0, 50)), SimHasher.simhash(features(0, 50)))).isZero();
        assertThat(SimHasher.similarity(5L, 5L)).isEqualTo(1.0);
    }

    @Test
    void nearDuplicatesAreClose() {
        long a = SimHasher.simhash(features(0, 60));
        long b = SimHasher.simhash(features(3, 63)); // 57 of 60 shared
        assertThat(SimHasher.hamming(a, b)).isLessThan(14);
    }

    @Test
    void unrelatedInputsAreAroundHalfTheBits() {
        long a = SimHasher.simhash(features(0, 60));
        long b = SimHasher.simhash(features(1000, 1060));
        assertThat(SimHasher.hamming(a, b)).isBetween(18, 46);
    }
}
