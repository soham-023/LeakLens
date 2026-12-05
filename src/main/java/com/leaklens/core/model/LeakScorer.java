package com.leaklens.core.model;

import com.leaklens.core.hash.MinHasher;
import com.leaklens.core.hash.SimHasher;
import com.leaklens.core.vault.QuestionFingerprint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Combines three privacy-preserving similarity signals into a leak probability using a
 * tiny logistic regression: MinHash Jaccard, SimHash similarity, numeric-token overlap.
 */
public final class LeakScorer {

    public static final double JACCARD_SIGNAL = 0.25;
    public static final double SIMHASH_SIGNAL = 0.75;
    public static final double NUMERIC_SIGNAL = 0.6;

    private final LogisticRegression model;

    public LeakScorer(LogisticRegression model) {
        this.model = model;
    }

    public static double[] features(QuestionFingerprint question, QuestionFingerprint text) {
        double j = MinHasher.estimateJaccard(question.minhash(), text.minhash());
        double s = SimHasher.similarity(question.simhash(), text.simhash());
        double n;
        if (question.numberHashes().isEmpty()) {
            n = j; // no numbers in the question: neutral fallback to lexical overlap
        } else {
            long hit = question.numberHashes().stream().filter(text.numberHashes()::contains).count();
            n = (double) hit / question.numberHashes().size();
        }
        return new double[]{j, s, n};
    }

    public ScoreResult score(QuestionFingerprint question, QuestionFingerprint text) {
        double[] f = features(question, text);
        double p = model.predict(f);
        List<String> fired = new ArrayList<>();
        if (f[0] >= JACCARD_SIGNAL) {
            fired.add(String.format(Locale.ROOT, "minhash_jaccard=%.2f (shingle overlap)", f[0]));
        }
        if (f[1] >= SIMHASH_SIGNAL) {
            fired.add(String.format(Locale.ROOT, "simhash_similarity=%.2f (near-duplicate wording)", f[1]));
        }
        if (f[2] >= NUMERIC_SIGNAL && !question.numberHashes().isEmpty()) {
            fired.add(String.format(Locale.ROOT, "numeric_overlap=%.2f (same numbers)", f[2]));
        }
        return new ScoreResult(round(p), round(f[0]), round(f[1]), round(f[2]), List.copyOf(fired));
    }

    public LogisticRegression model() {
        return model;
    }

    private static double round(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
