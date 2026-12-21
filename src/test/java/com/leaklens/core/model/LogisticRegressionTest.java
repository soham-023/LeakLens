package com.leaklens.core.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class LogisticRegressionTest {

    @Test
    void untrainedModelPredictsOneHalf() {
        assertThat(new LogisticRegression(3).predict(new double[]{0.9, 0.1, 0.4})).isCloseTo(0.5, within(1e-12));
    }

    @Test
    void learnsLinearlySeparableData() {
        List<double[]> x = new ArrayList<>();
        List<Integer> y = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            double v = i / 50.0;
            x.add(new double[]{v});
            y.add(v >= 0.5 ? 1 : 0);
        }
        LogisticRegression lr = new LogisticRegression(1);
        lr.fit(x, y, 3000, 2.0, 0.0);
        assertThat(lr.accuracy(x, y)).isGreaterThanOrEqualTo(0.95);
        assertThat(lr.weights()[0]).isPositive();
        assertThat(lr.predict(new double[]{0.95})).isGreaterThan(0.8);
        assertThat(lr.predict(new double[]{0.05})).isLessThan(0.2);
    }

    @Test
    void l2PenaltyShrinksWeights() {
        List<double[]> x = List.of(new double[]{0}, new double[]{1});
        List<Integer> y = List.of(0, 1);
        LogisticRegression free = new LogisticRegression(1);
        LogisticRegression penalised = new LogisticRegression(1);
        free.fit(x, y, 500, 1.0, 0.0);
        penalised.fit(x, y, 500, 1.0, 0.5);
        assertThat(Math.abs(penalised.weights()[0])).isLessThan(Math.abs(free.weights()[0]));
    }

    @Test
    void weightsAreDefensivelyCopied() {
        LogisticRegression lr = new LogisticRegression(new double[]{1.0, 2.0}, 0.5);
        lr.weights()[0] = 99;
        assertThat(lr.weights()[0]).isEqualTo(1.0);
    }

    @Test
    void rejectsMismatchedOrEmptyInput() {
        LogisticRegression lr = new LogisticRegression(1);
        assertThatThrownBy(() -> lr.fit(List.of(), List.of(), 10, 0.1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> lr.fit(List.<double[]>of(new double[]{1}), List.of(1, 0), 10, 0.1, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
