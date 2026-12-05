package com.leaklens.core.text;

import java.util.Map;

/**
 * Rule-based Devanagari to Latin transliteration (Hindi / Marathi).
 *
 * <p>Handles the inherent schwa, virama, vowel signs (matras), anusvara and
 * word-final schwa deletion. Long vowels are folded to short ones (aa->a,
 * ee->i, oo->u) because leaked "Hinglish" text spells them inconsistently.
 * Non-Devanagari characters pass through unchanged.
 */
public final class DevanagariTransliterator {

    private static final Map<Character, String> CONSONANTS = Map.ofEntries(
            Map.entry('क', "k"), Map.entry('ख', "kh"), Map.entry('ग', "g"), Map.entry('घ', "gh"),
            Map.entry('ङ', "n"), Map.entry('च', "ch"), Map.entry('छ', "chh"), Map.entry('ज', "j"),
            Map.entry('झ', "jh"), Map.entry('ञ', "n"), Map.entry('ट', "t"), Map.entry('ठ', "th"),
            Map.entry('ड', "d"), Map.entry('ढ', "dh"), Map.entry('ण', "n"), Map.entry('त', "t"),
            Map.entry('थ', "th"), Map.entry('द', "d"), Map.entry('ध', "dh"), Map.entry('न', "n"),
            Map.entry('प', "p"), Map.entry('फ', "ph"), Map.entry('ब', "b"), Map.entry('भ', "bh"),
            Map.entry('म', "m"), Map.entry('य', "y"), Map.entry('र', "r"), Map.entry('ल', "l"),
            Map.entry('व', "v"), Map.entry('श', "sh"), Map.entry('ष', "sh"), Map.entry('स', "s"),
            Map.entry('ह', "h"), Map.entry('ळ', "l"));

    private static final Map<Character, String> VOWELS = Map.ofEntries(
            Map.entry('अ', "a"), Map.entry('आ', "a"), Map.entry('इ', "i"), Map.entry('ई', "i"),
            Map.entry('उ', "u"), Map.entry('ऊ', "u"), Map.entry('ए', "e"), Map.entry('ऐ', "ai"),
            Map.entry('ओ', "o"), Map.entry('औ', "au"), Map.entry('ऋ', "ri"), Map.entry('ऑ', "o"),
            Map.entry('ऍ', "e"));

    private static final Map<Character, String> MATRAS = Map.ofEntries(
            Map.entry('ा', "a"), Map.entry('ि', "i"), Map.entry('ी', "i"), Map.entry('ु', "u"),
            Map.entry('ू', "u"), Map.entry('ृ', "ri"), Map.entry('े', "e"), Map.entry('ै', "ai"),
            Map.entry('ो', "o"), Map.entry('ौ', "au"), Map.entry('ॉ', "o"), Map.entry('ॅ', "e"));

    private static final char VIRAMA = '्';
    private static final char NUKTA = '़';

    public String transliterate(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(input.length() + 16);
        int n = input.length();
        for (int i = 0; i < n; i++) {
            char c = input.charAt(i);
            String cons = CONSONANTS.get(c);
            if (cons != null) {
                out.append(cons);
                int j = i + 1;
                if (j < n && input.charAt(j) == NUKTA) {
                    j++;
                    i++;
                }
                char next = j < n ? input.charAt(j) : ' ';
                if (next == VIRAMA) {
                    i++; // dead consonant, no vowel
                } else if (MATRAS.containsKey(next)) {
                    out.append(MATRAS.get(next));
                    i++;
                } else if (isDevanagariLetter(next) || isModifier(next)) {
                    out.append('a'); // inherent schwa inside the word
                }
                // else: word-final schwa deletion
                continue;
            }
            String vowel = VOWELS.get(c);
            if (vowel != null) {
                out.append(vowel);
            } else if (c == 'ं' || c == 'ँ') {
                out.append('n');
            } else if (c == 'ः') {
                out.append('h');
            } else if (c == '।' || c == '॥') {
                out.append('.');
            } else if (c == NUKTA || c == VIRAMA || MATRAS.containsKey(c)) {
                // stray sign, drop
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    public static boolean containsDevanagari(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0900' && c <= '\u097F') {
                return true;
            }
        }
        return false;
    }

    private static boolean isDevanagariLetter(char c) {
        return CONSONANTS.containsKey(c) || VOWELS.containsKey(c);
    }

    private static boolean isModifier(char c) {
        return c == 'ं' || c == 'ँ' || c == 'ः';
    }
}
