package com.leaklens.core.text;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneticKeyTest {

    @Test
    void englishAndTransliteratedSpellingsCollapse() {
        assertThat(PhoneticKey.of("velocity")).isEqualTo(PhoneticKey.of("velositi"));
        assertThat(PhoneticKey.of("phone")).isEqualTo(PhoneticKey.of("fone"));
        assertThat(PhoneticKey.of("station")).isEqualTo(PhoneticKey.of("steshan"));
    }

    @Test
    void aspiratesAndDoubledLettersFold() {
        assertThat(PhoneticKey.of("bhaar")).isEqualTo(PhoneticKey.of("baar"));
        assertThat(PhoneticKey.of("khana")).isEqualTo(PhoneticKey.of("kana"));
        assertThat(PhoneticKey.of("matter")).isEqualTo(PhoneticKey.of("mater"));
    }

    @Test
    void initialVowelBecomesAAndInnerVowelsDrop() {
        assertThat(PhoneticKey.of("energy")).startsWith("a");
        assertThat(PhoneticKey.of("velocity")).isEqualTo("vlst");
    }

    @Test
    void isCaseInsensitiveAndHandlesEmpty() {
        assertThat(PhoneticKey.of("Velocity")).isEqualTo(PhoneticKey.of("velocity"));
        assertThat(PhoneticKey.of("")).isEmpty();
    }

    @Test
    void differentWordsStayDifferent() {
        assertThat(PhoneticKey.of("velocity")).isNotEqualTo(PhoneticKey.of("momentum"));
    }
}
