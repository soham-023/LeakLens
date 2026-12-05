package com.leaklens.core.model;

import java.util.List;

/** Minimal binary logistic regression trained with full-batch gradient descent + L2. */
public final class LogisticRegression {

    private final double[] weights;
    private double bias;

    public LogisticRegression(int numFeatures) {
        this.weights = new double[numFeatures];
    }

    public LogisticRegression(double[] weights, double bias) {
        this.weights = weights.clone();
        this.bias = bias;
    }

    public void fit(List<double[]> x, List<Integer> y, int epochs, double learningRate, double l2) {
        if (x.size() != y.size() || x.isEmpty()) {
            throw new IllegalArgumentException("x and y must be non-empty and of equal size");
        }
        int n = x.size();
        int d = weights.length;
        for (int epoch = 0; epoch < epochs; epoch++) {
            double[] gw = new double[d];
            double gb = 0;
            for (int i = 0; i < n; i++) {
                double err = predict(x.get(i)) - y.get(i);
                double[] xi = x.get(i);
                for (int j = 0; j < d; j++) {
                    gw[j] += err * xi[j];
                }
                gb += err;
            }
            for (int j = 0; j < d; j++) {
                weights[j] -= learningRate * (gw[j] / n + l2 * weights[j]);
            }
            bias -= learningRate * gb / n;
        }
    }

    public double predict(double[] features) {
        double z = bias;
        for (int j = 0; j < weights.length; j++) {
            z += weights[j] * features[j];
        }
        return 1.0 / (1.0 + Math.exp(-z));
    }

    public double accuracy(List<double[]> x, List<Integer> y) {
        int ok = 0;
        for (int i = 0; i < x.size(); i++) {
            if ((predict(x.get(i)) >= 0.5 ? 1 : 0) == y.get(i)) {
                ok++;
            }
        }
        return (double) ok / x.size();
    }

    public double[] weights() {
        return weights.clone();
    }

    public double bias() {
        return bias;
    }
}
