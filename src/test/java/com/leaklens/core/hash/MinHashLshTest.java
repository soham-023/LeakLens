package com.leaklens.core.hash;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MinHashLshTest {

    private final MinHasher mh = new MinHasher(128, 7);

    /** Two sets sharing {@code shared} of their {@code size} elements each. */
    private static List<List<Long>> pair(int size, int shared, long offset) {
        List<Long> a = new ArrayList<>();
        List<Long> b = new ArrayList<>();
        for (int i = 0; i < shared; i++) {
            a.add(offset + i);
            b.add(offset + i);
        }
        for (int i = 0; i < size - shared; i++) {
            a.add(offset + 1_000_000L + i);
            b.add(offset + 2_000_000L + i);
        }
        return List.of(a, b);
    }

    private static double trueJaccard(int size, int shared) {
        return (double) shared / (2 * size - shared);
    }

    @Test
    void identicalSetsEstimateOne() {
        List<List<Long>> p = pair(300, 300, 0);
        assertThat(MinHasher.estimateJaccard(mh.signature(p.get(0)), mh.signature(p.get(1)))).isEqualTo(1.0);
    }

    @Test
    void estimateIsWithinToleranceOfTrueJaccard() {
        int[][] cases = {{1000, 667}, {1000, 333}, {1000, 100}};
        for (int[] c : cases) {
            List<List<Long>> p = pair(c[0], c[1], c[1] * 10_000_000L);
            double est = MinHasher.estimateJaccard(mh.signature(p.get(0)), mh.signature(p.get(1)));
            assertThat(est).as("J=%.3f", trueJaccard(c[0], c[1])).isCloseTo(trueJaccard(c[0], c[1]),
                    org.assertj.core.data.Offset.offset(0.12));
        }
    }

    @Test
    void lshRecallsHighSimilarityPairs() {
        LshIndex<Integer> lsh = new LshIndex<>(32, 4);
        int trials = 100;
        List<long[]> queries = new ArrayList<>();
        for (int t = 0; t < trials; t++) {
            List<List<Long>> p = pair(200, 180, t * 10_000_000L); // J ~ 0.82
            lsh.add(t, mh.signature(p.get(0)));
            queries.add(mh.signature(p.get(1)));
        }
        int hits = 0;
        for (int t = 0; t < trials; t++) {
            if (lsh.candidates(queries.get(t)).contains(t)) {
                hits++;
            }
        }
        assertThat(hits / (double) trials).isGreaterThanOrEqualTo(0.95);
    }

    @Test
    void lshRarelyReturnsDissimilarPairs() {
        LshIndex<Integer> lsh = new LshIndex<>(32, 4);
        int trials = 100;
        int falseCandidates = 0;
        for (int t = 0; t < trials; t++) {
            List<List<Long>> p = pair(200, 10, t * 10_000_000L); // J ~ 0.026
            lsh.add(t, mh.signature(p.get(0)));
            if (lsh.candidates(mh.signature(p.get(1))).contains(t)) {
                falseCandidates++;
            }
        }
        assertThat(falseCandidates).isLessThanOrEqualTo(5);
        assertThat(lsh.threshold()).isBetween(0.35, 0.5);
    }
}
