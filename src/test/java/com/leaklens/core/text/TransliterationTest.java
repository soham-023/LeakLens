package com.leaklens.core.text;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TransliterationTest {

    private final DevanagariTransliterator t = new DevanagariTransliterator();

    @Test
    void basicWordsWithInherentAndFinalSchwa() {
        assertThat(t.transliterate("नमस्ते")).isEqualTo("namaste");
        assertThat(t.transliterate("भारत")).isEqualTo("bharat");
        assertThat(t.transliterate("कार")).isEqualTo("kar");
    }

    @Test
    void viramaConjunctsMatrasAndAnusvara() {
        assertThat(t.transliterate("क्षमता")).isEqualTo("kshamata");
        assertThat(t.transliterate("में")).isEqualTo("men");
        assertThat(t.transliterate("ऑक्सीजन")).isEqualTo("oksijan");
    }

    @Test
    void latinAndDigitsPassThrough() {
        assertThat(t.transliterate("20 m/s की")).isEqualTo("20 m/s ki");
    }

    @Test
    void phoneticKeyBridgesEnglishAndTransliteratedHindi() {
        assertThat(PhoneticKey.of(t.transliterate("वेलोसिटी"))).isEqualTo(PhoneticKey.of("velocity"));
        assertThat(PhoneticKey.of(t.transliterate("डिस्प्लेसमेंट"))).isEqualTo(PhoneticKey.of("displacement"));
        assertThat(PhoneticKey.of(t.transliterate("फोटोसिंथेसिस"))).isEqualTo(PhoneticKey.of("photosynthesis"));
    }

    @Test
    void containsDevanagariDetection() {
        assertThat(DevanagariTransliterator.containsDevanagari("abc हिंदी")).isTrue();
        assertThat(DevanagariTransliterator.containsDevanagari("abc")).isFalse();
    }
}
