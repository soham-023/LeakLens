package com.leaklens.core.hash;

/** Fast 64-bit mixing (SplitMix64 finaliser). */
public final class Hashing {

    private Hashing() {
    }

    public static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    /** Unkeyed 64-bit hash of a string; used only in tests and for unkeyed experiments. */
    public static long hash64(String s) {
        long h = 0x9E3779B97F4A7C15L;
        for (int i = 0; i < s.length(); i++) {
            h = mix64(h ^ s.charAt(i));
        }
        return h;
    }
}
