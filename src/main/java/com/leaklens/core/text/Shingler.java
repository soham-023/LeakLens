package com.leaklens.core.text;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Character and word shingles over the canonical phonetic token stream. */
public final class Shingler {

    private Shingler() {
    }

    /** Character k-grams of the space-joined text (prefixed "c:"). */
    public static Set<String> charShingles(String text, int k) {
        Set<String> out = new LinkedHashSet<>();
        if (text.isEmpty()) {
            return out;
        }
        if (text.length() <= k) {
            out.add("c:" + text);
            return out;
        }
        for (int i = 0; i + k <= text.length(); i++) {
            out.add("c:" + text.substring(i, i + k));
        }
        return out;
    }

    /** Word n-grams (prefixed "w{n}:"). */
    public static Set<String> wordShingles(List<String> tokens, int n) {
        Set<String> out = new LinkedHashSet<>();
        for (int i = 0; i + n <= tokens.size(); i++) {
            out.add("w" + n + ":" + String.join("_", tokens.subList(i, i + n)));
        }
        return out;
    }

    /** Feature set used for MinHash: char 4-grams plus word unigrams. */
    public static Set<String> minhashFeatures(NormalizedText t) {
        Set<String> s = charShingles(t.canonical(), 4);
        s.addAll(wordShingles(t.keys(), 1));
        return s;
    }
}
