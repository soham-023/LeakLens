package com.leaklens.core.model;

import java.util.List;

/**
 * Score for one (sealed question, suspicious text) pair.
 *
 * @param probability   calibrated leak probability from the logistic model
 * @param jaccard       MinHash Jaccard estimate over keyed shingles
 * @param simhash       SimHash similarity (1 - hamming/64)
 * @param numericOverlap share of the question's numeric tokens present in the text
 * @param firedSignals  human-readable list of the signals that fired
 */
public record ScoreResult(double probability, double jaccard, double simhash, double numericOverlap,
                          List<String> firedSignals) {

    public boolean isLeak(double threshold) {
        return probability >= threshold;
    }
}
