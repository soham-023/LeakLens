package com.leaklens.core.text;

/**
 * A small, deterministic phonetic key so that an English word and the same word
 * spelled phonetically in transliterated Hindi ("velocity" / "वेलोसिटी" -> "velositi")
 * collapse to the same consonant skeleton ("vlst").
 *
 * <p>Steps: spelling-to-sound rewrites (tion->shan, ph->f, c->s/k, w->v, ...),
 * aspirate folding (kh->k, bh->b, ...), doubled-letter collapse, any initial vowel
 * mapped to 'a', and non-initial vowels dropped.
 */
public final class PhoneticKey {

    private PhoneticKey() {
    }

    public static String of(String word) {
        if (word.isEmpty()) {
            return word;
        }
        String w = word.toLowerCase();
        w = w.replace("tion", "shan").replace("sion", "shan")
                .replace("ph", "f").replace("ck", "k").replace("qu", "kv")
                .replaceAll("c(?=[eiy])", "s").replace('c', 'k')
                .replace('q', 'k').replace("x", "ks").replace('w', 'v')
                .replace('z', 'j').replace('y', 'i')
                .replace("sh", "s").replace("th", "t").replace("dh", "d")
                .replace("kh", "k").replace("gh", "g").replace("bh", "b")
                .replace("jh", "j").replace("hh", "h");
        StringBuilder sb = new StringBuilder(w.length());
        char prev = 0;
        for (int i = 0; i < w.length(); i++) {
            char ch = w.charAt(i);
            if (ch == prev) {
                continue;
            }
            prev = ch;
            if (sb.isEmpty()) {
                sb.append(isVowel(ch) ? 'a' : ch);
            } else if (!isVowel(ch) && ch != 'h') {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static boolean isVowel(char c) {
        return c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u';
    }
}
