package com.leaklens.core.text;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextNormalizerTest {

    private final TextNormalizer n = new TextNormalizer();

    @Test
    void nfkcFoldsFullWidthDigitsAndLetters() {
        NormalizedText t = n.normalize("ＡＢＣ velocity ２０ m/s");
        assertThat(t.numbers()).contains("20");
        assertThat(t.surface()).contains("abc", "velocity");
    }

    @Test
    void devanagariDigitsMapToAscii() {
        assertThat(TextNormalizer.mapDevanagariDigits("५ सेकंड, २०२६")).isEqualTo("5 सेकंड, 2026");
        assertThat(n.normalize("समय ५ सेकंड").numbers()).containsExactly("5");
    }

    @Test
    void ocrConfusionsFoldToTheCleanForm() {
        NormalizedText clean = n.normalize("The block of mass rests on a horizontal surface");
        NormalizedText noisy = n.normalize("The b1ock of rnass rests 0n a horizonta| surface");
        assertThat(noisy.keys()).isEqualTo(clean.keys());
    }

    @Test
    void midWordCapitalIFoldsToL() {
        assertThat(TextNormalizer.ocrFold("frictionIess")).isEqualTo("frictionless");
        assertThat(TextNormalizer.ocrFold("Iron")).isEqualTo("Iron"); // word-initial I is kept
        assertThat(TextNormalizer.ocrFold("v0lume")).isEqualTo("volume");
        assertThat(TextNormalizer.ocrFold("100")).isEqualTo("100"); // pure numbers untouched
    }

    @Test
    void optionLabelsAndQuestionNumbersAreStripped() {
        NormalizedText t = n.normalize("Q12. Which gas? (a) oxygen (b) neon\nC) argon\n(3) helium");
        assertThat(t.surface()).containsExactly("gas", "oxygen", "neon", "argon", "helium");
        assertThat(t.numbers()).isEmpty();
    }

    @Test
    void numbersAreSplitFromUnitsAndCanonicalised() {
        NormalizedText t = n.normalize("speed 20m/s after 5.0 s, conc 0.001 M");
        assertThat(t.numbers()).containsExactlyInAnyOrder("20", "5", "0.001");
    }

    @Test
    void stopwordsInEnglishAndHindiAreRemoved() {
        NormalizedText t = n.normalize("what is the velocity ki kar ka hai");
        assertThat(t.surface()).containsExactly("velocity", "kar");
    }

    @Test
    void blankInputIsEmpty() {
        assertThat(n.normalize("   ").isEmpty()).isTrue();
        assertThat(n.normalize(null).isEmpty()).isTrue();
    }
}
