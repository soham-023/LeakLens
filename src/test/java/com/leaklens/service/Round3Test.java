package com.leaklens.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class Round3Test {

    @Test
    void roundsHalfUpToThreeDecimals() {
        assertThat(LeakLensService.round3(10.34567)).isEqualTo(10.346);
        assertThat(LeakLensService.round3(-7.0624)).isEqualTo(-7.062);
        assertThat(LeakLensService.round3(0.9965)).isEqualTo(0.997);
        assertThat(LeakLensService.round3(1.0)).isEqualTo(1.0);
    }
}
