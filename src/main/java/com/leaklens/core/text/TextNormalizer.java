package com.leaklens.core.text;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Turns messy leaked text (OCR output, re-typed text, Hinglish / Devanagari) into a
 * canonical token stream. Applied identically to sealed questions at registration
 * time and to suspicious text at scan time, so every fold is symmetric.
 *
 * <ol>
 *   <li>Unicode NFKC (full-width digits, ligatures, compatibility forms)</li>
 *   <li>Devanagari digits ०-९ to ASCII 0-9</li>
 *   <li>Rule-based Devanagari to Latin transliteration</li>
 *   <li>Option labels "(a)", "B)", "(3)" and question numbers "Q12." stripped</li>
 *   <li>OCR-confusion folding: 0->o and 1/|->l inside words, mid-word I->l, rn->m</li>
 *   <li>Stopwords (English + transliterated Hindi/Marathi function words) removed</li>
 *   <li>Phonetic key per word</li>
 * </ol>
 */
public final class TextNormalizer {

    private static final Pattern OPTION_LABEL =
            Pattern.compile("(?i)(^|\\s)[(\\[]\\s*(?:[a-d]|[1-4]|i{1,3}|iv)\\s*[)\\]]|(?im)(^|\\s)(?:[a-d]|[1-4])\\)(?=\\s)");
    private static final Pattern LINE_LABEL =
            Pattern.compile("(?im)^\\s*(?:q(?:uestion)?\\.?\\s*\\d{1,3}|\\d{1,3}|[a-d])\\s*[.):-]\\s+");
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final Pattern DIGIT_LETTER_BOUNDARY = Pattern.compile("(?<=\\d)(?=[a-z])|(?<=[a-z])(?=\\d)");

    private static final Set<String> STOPWORDS = Set.copyOf(List.of(
            // English
            "a", "an", "the", "of", "is", "are", "was", "were", "to", "in", "on", "at", "by", "for",
            "with", "and", "or", "as", "its", "it", "this", "that", "which", "what", "from", "be",
            "if", "then", "than", "into", "has", "have", "will", "would", "can", "when", "following",
            "how", "many", "much", "following", "during", "these", "those", "do", "does",
            // transliterated Hindi / Marathi function words
            "ki", "ka", "ke", "se", "hai", "hain", "he", "ek", "ko", "men", "mein", "me", "aur", "kya",
            "kitna", "kitni", "kitne", "kitana", "kitani", "kitane", "hota", "hoti", "hote", "par", "yadi",
            "to", "liye", "lie", "kaun", "kis", "kisa", "sa", "si", "tatha", "ya", "jo", "gaya", "gayi",
            "kiya", "karta", "karti", "ne", "bhi", "nahi", "nahin", "hoga", "hogi", "isa", "is", "us",
            "usa", "va", "ani", "ahe", "kay", "kiti", "hoke", "hokar", "tak", "takk", "mi"));

    private final DevanagariTransliterator transliterator = new DevanagariTransliterator();

    public NormalizedText normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return new NormalizedText(List.of(), List.of(), Set.of());
        }
        String s = Normalizer.normalize(raw, Normalizer.Form.NFKC);
        s = mapDevanagariDigits(s);
        if (DevanagariTransliterator.containsDevanagari(s)) {
            s = transliterator.transliterate(s);
        }
        s = LINE_LABEL.matcher(s).replaceAll(" ");
        s = OPTION_LABEL.matcher(s).replaceAll(" ");

        List<String> surface = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        Set<String> numbers = new LinkedHashSet<>();
        // split on anything that is not a letter, digit, dot or pipe
        for (String rawTok : s.split("[^\\p{L}\\p{N}.|]+")) {
            String tok = trimDots(rawTok);
            if (tok.isEmpty()) {
                continue;
            }
            String folded = ocrFold(tok).toLowerCase(Locale.ROOT);
            for (String part : splitDigitsLetters(folded)) {
                part = trimDots(part);
                if (part.isEmpty()) {
                    continue;
                }
                if (NUMBER.matcher(part).matches()) {
                    numbers.add(stripTrailingZeros(part));
                    continue;
                }
                part = part.replace(".", "").replace("rn", "m");
                if (part.isEmpty() || STOPWORDS.contains(part) || !part.chars().allMatch(Character::isLetter)) {
                    continue;
                }
                surface.add(part);
                keys.add(PhoneticKey.of(part));
            }
        }
        return new NormalizedText(List.copyOf(surface), List.copyOf(keys), Set.copyOf(numbers));
    }

    static String mapDevanagariDigits(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append(c >= '\u0966' && c <= '\u096F' ? (char) ('0' + (c - '\u0966')) : c);
        }
        return sb.toString();
    }

    /** OCR confusion folding on a single original-case token. */
    static String ocrFold(String tok) {
        long letters = tok.chars().filter(Character::isLetter).count();
        long digits = tok.chars().filter(Character::isDigit).count();
        boolean hasLower = tok.chars().anyMatch(Character::isLowerCase);
        StringBuilder sb = new StringBuilder(tok.length());
        for (int i = 0; i < tok.length(); i++) {
            char c = tok.charAt(i);
            if (letters > 0 && letters >= digits && (c == '0' || c == '1')) {
                sb.append(c == '0' ? 'o' : 'l');
            } else if (c == '|') {
                sb.append('l');
            } else if (c == 'I' && i > 0 && hasLower) {
                sb.append('l');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static List<String> splitDigitsLetters(String tok) {
        long letters = tok.chars().filter(Character::isLetter).count();
        long digits = tok.chars().filter(Character::isDigit).count();
        if (letters > 0 && digits > 0) {
            return List.of(DIGIT_LETTER_BOUNDARY.split(tok));
        }
        return List.of(tok);
    }

    private static String trimDots(String t) {
        int b = 0;
        int e = t.length();
        while (b < e && (t.charAt(b) == '.' || t.charAt(b) == '|' && e - b == 1)) {
            b++;
        }
        while (e > b && t.charAt(e - 1) == '.') {
            e--;
        }
        return t.substring(b, e);
    }

    private static String stripTrailingZeros(String n) {
        if (!n.contains(".")) {
            return n.replaceFirst("^0+(?=\\d)", "");
        }
        String r = n.replaceFirst("0+$", "");
        return r.endsWith(".") ? r.substring(0, r.length() - 1) : r;
    }
}
