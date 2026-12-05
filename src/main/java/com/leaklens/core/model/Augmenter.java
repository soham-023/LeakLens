package com.leaklens.core.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Synthetic perturbations that mimic how leaked questions mutate as they are forwarded:
 * OCR noise, option reordering, word drops, light paraphrase, chat wrappers and
 * Hinglish respelling. Used only to build the bundled synthetic training set.
 */
public final class Augmenter {

    private static final Map<String, String> SYNONYMS = Map.ofEntries(
            Map.entry("what", "find"), Map.entry("calculate", "compute"), Map.entry("find", "determine"),
            Map.entry("placed", "kept"), Map.entry("required", "needed"), Map.entry("expected", "likely"),
            Map.entry("value", "magnitude"), Map.entry("amount", "quantity"), Map.entry("total", "overall"),
            Map.entry("which", "identify"), Map.entry("correct", "right"), Map.entry("given", "provided"),
            Map.entry("increases", "rises"), Map.entry("decreases", "falls"), Map.entry("produced", "formed"),
            Map.entry("approximately", "about"), Map.entry("uniformly", "steadily"), Map.entry("complete", "full"));

    private static final String[] CHATTER = {
            "100% real paper leaked tonight, share fast:", "forwarded many times", "bhai ye paper kal ka hai",
            "URGENT tomorrow paper", "dekho question aa gaya", "confirm hai, paid group se mila"};

    private static final String[] HINDI_FILLERS = {"ka", "ki", "hai", "se", "me", "kitna", "ko"};

    private final Random rnd;

    public Augmenter(long seed) {
        this.rnd = new Random(seed);
    }

    public String ocrNoise(String text, double rate) {
        StringBuilder sb = new StringBuilder(text.length() + 8);
        for (char c : text.toCharArray()) {
            if (rnd.nextDouble() < rate) {
                switch (c) {
                    case 'o' -> sb.append('0');
                    case 'l' -> sb.append('1');
                    case 'i' -> sb.append(rnd.nextBoolean() ? 'l' : '1');
                    case 'm' -> sb.append("rn");
                    case 'e' -> sb.append('c');
                    case ' ' -> { /* dropped space */ }
                    default -> sb.append(c);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Shuffles sentences / option chunks, as when options are re-typed in a different order. */
    public String shuffleChunks(String text) {
        List<String> chunks = new ArrayList<>(Arrays.asList(text.split("(?<=[?.])\\s+|\\s(?=\\([a-d]\\))")));
        Collections.shuffle(chunks, rnd);
        return String.join(" ", chunks);
    }

    public String dropWords(String text, double p) {
        List<String> out = new ArrayList<>();
        for (String w : text.split("\\s+")) {
            if (rnd.nextDouble() >= p || w.matches(".*\\d.*")) {
                out.add(w);
            }
        }
        return String.join(" ", out);
    }

    public String paraphrase(String text) {
        List<String> out = new ArrayList<>();
        for (String w : text.split("\\s+")) {
            String s = SYNONYMS.get(w.toLowerCase());
            out.add(s != null ? s : w);
        }
        return String.join(" ", out);
    }

    public String chatWrap(String text) {
        return CHATTER[rnd.nextInt(CHATTER.length)] + " " + text + " " + CHATTER[rnd.nextInt(CHATTER.length)];
    }

    /** Respell like romanised Hindi chat and sprinkle in Hindi function words. */
    public String hinglish(String text) {
        List<String> out = new ArrayList<>();
        for (String w : text.split("\\s+")) {
            String x = w;
            if (rnd.nextDouble() < 0.6) {
                x = x.replace("tion", "shan").replace("ee", "i").replace("ph", "f")
                        .replaceAll("c(?=[aou])", "k").replaceAll("y$", "i");
            }
            out.add(x);
            if (rnd.nextDouble() < 0.25) {
                out.add(HINDI_FILLERS[rnd.nextInt(HINDI_FILLERS.length)]);
            }
        }
        return String.join(" ", out);
    }

    public String chatter() {
        return CHATTER[rnd.nextInt(CHATTER.length)] + " " + CHATTER[rnd.nextInt(CHATTER.length)];
    }

    public Random random() {
        return rnd;
    }
}
