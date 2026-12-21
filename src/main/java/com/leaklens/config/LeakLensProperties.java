package com.leaklens.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tuning knobs for LeakLens. Values are checked when the application binds them so a
 * misconfigured deployment fails at startup instead of producing silently wrong matches.
 */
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

    /** Minimum master secret length; HMAC keys shorter than this are too easy to brute-force. */
    public static final int MIN_SECRET_LENGTH = 16;

    public LeakLensProperties {
        if (masterSecret == null || masterSecret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalArgumentException(
                    "leaklens.master-secret must be at least " + MIN_SECRET_LENGTH + " characters");
        }
        if (minhashSize <= 0 || lshBands <= 0 || lshRows <= 0) {
            throw new IllegalArgumentException("leaklens.minhash-size, lsh-bands and lsh-rows must be positive");
        }
        if ((long) lshBands * lshRows > minhashSize) {
            throw new IllegalArgumentException("leaklens.lsh-bands * lsh-rows (" + (lshBands * lshRows)
                    + ") must not exceed leaklens.minhash-size (" + minhashSize + ")");
        }
        if (!(leakThreshold > 0 && leakThreshold < 1)) {
            throw new IllegalArgumentException("leaklens.leak-threshold must be strictly between 0 and 1");
        }
        if (exhaustiveLimit < 0) {
            throw new IllegalArgumentException("leaklens.exhaustive-limit must not be negative");
        }
    }
}
