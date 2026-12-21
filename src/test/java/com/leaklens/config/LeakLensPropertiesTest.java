package com.leaklens.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LeakLensPropertiesTest {

    private static final String SECRET = "0123456789abcdef-test";

    @Test
    void acceptsDefaults() {
        assertThatCode(() -> new LeakLensProperties(SECRET, 128, 32, 4, 0.5, 5000, true, 42))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsShortSecret() {
        assertThatThrownBy(() -> new LeakLensProperties("short", 128, 32, 4, 0.5, 5000, true, 42))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("master-secret");
    }

    @Test
    void rejectsBandsTimesRowsLargerThanSignature() {
        assertThatThrownBy(() -> new LeakLensProperties(SECRET, 64, 32, 4, 0.5, 5000, true, 42))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not exceed");
    }

    @Test
    void rejectsThresholdOutsideOpenUnitInterval() {
        assertThatThrownBy(() -> new LeakLensProperties(SECRET, 128, 32, 4, 1.0, 5000, true, 42))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LeakLensProperties(SECRET, 128, 32, 4, 0.0, 5000, true, 42))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNegativeExhaustiveLimit() {
        assertThatThrownBy(() -> new LeakLensProperties(SECRET, 128, 32, 4, 0.5, -1, true, 42))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
