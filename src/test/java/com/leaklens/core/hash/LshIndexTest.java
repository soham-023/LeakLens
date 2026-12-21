package com.leaklens.core.hash;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class LshIndexTest {

    private static long[] sig(int len, long base) {
        long[] s = new long[len];
        for (int i = 0; i < len; i++) {
            s[i] = base + i;
        }
        return s;
    }

    @Test
    void identicalSignatureIsAlwaysACandidate() {
        LshIndex<String> idx = new LshIndex<>(8, 4);
        idx.add("a", sig(32, 1000));
        assertThat(idx.candidates(sig(32, 1000))).containsExactly("a");
    }

    @Test
    void oneMatchingBandIsEnough() {
        LshIndex<String> idx = new LshIndex<>(8, 4);
        long[] stored = sig(32, 1000);
        idx.add("a", stored);
        long[] probe = sig(32, 5000);
        System.arraycopy(stored, 8, probe, 8, 4); // band 2 identical, every other band different
        assertThat(idx.candidates(probe)).containsExactly("a");
    }

    @Test
    void disjointSignatureFindsNothingAndClearEmpties() {
        LshIndex<String> idx = new LshIndex<>(8, 4);
        idx.add("a", sig(32, 1000));
        assertThat(idx.candidates(sig(32, 9000))).isEmpty();
        idx.clear();
        assertThat(idx.candidates(sig(32, 1000))).isEmpty();
    }

    @Test
    void thresholdFollowsBandRowFormula() {
        assertThat(new LshIndex<String>(32, 4).threshold()).isCloseTo(Math.pow(1.0 / 32, 0.25), within(1e-12));
    }

    @Test
    void rejectsShortSignatures() {
        LshIndex<String> idx = new LshIndex<>(8, 4);
        assertThatThrownBy(() -> idx.add("a", new long[31])).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> idx.candidates(new long[10])).isInstanceOf(IllegalArgumentException.class);
    }
}
