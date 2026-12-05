package com.leaklens.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "leaklens")
public record LeakLensProperties(
        String masterSecret,
        int minhashSize,
        int lshBands,
        int lshRows,
        double leakThreshold,
        int exhaustiveLimit,
        boolean seedSynthetic,
        long modelSeed) {
}
