package com.leaklens.core.alert;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlertPolicyTest {

    @Test
    void belowKIsNoAlert() {
        assertThat(AlertPolicy.evaluate(0, 8, 2)).isEqualTo(Severity.NONE);
        assertThat(AlertPolicy.evaluate(1, 8, 2)).isEqualTo(Severity.WATCH);
        assertThat(Severity.WATCH.isAlert()).isFalse();
    }

    @Test
    void severityScalesWithShareOfPaperMatched() {
        assertThat(AlertPolicy.evaluate(2, 20, 2)).isEqualTo(Severity.MEDIUM);
        assertThat(AlertPolicy.evaluate(2, 8, 2)).isEqualTo(Severity.HIGH);
        assertThat(AlertPolicy.evaluate(4, 8, 2)).isEqualTo(Severity.CRITICAL);
        assertThat(AlertPolicy.evaluate(8, 8, 2)).isEqualTo(Severity.CRITICAL);
    }

    @Test
    void kIsRespected() {
        assertThat(AlertPolicy.evaluate(3, 8, 4)).isEqualTo(Severity.WATCH);
        assertThat(AlertPolicy.evaluate(4, 8, 4)).isEqualTo(Severity.CRITICAL);
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> AlertPolicy.evaluate(1, 0, 1)).isInstanceOf(IllegalArgumentException.class);
    }
}
