package com.leaklens.core.model;

import com.leaklens.core.text.TextNormalizer;
import com.leaklens.core.vault.FingerprintVault;
import com.leaklens.core.vault.QuestionFingerprint;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Builds a synthetic training set from bundled (made-up) questions and their augmented
 * leak variants, then fits the logistic combiner. Deterministic for a given seed.
 */
public final class ModelTrainer {

    public record TrainedModel(LeakScorer scorer, double trainingAccuracy, int examples) {
    }

    private static final String TRAINING_BODY = "__synthetic_training__";

    private ModelTrainer() {
    }

    public static TrainedModel train(List<String> questions, TextNormalizer normalizer,
                                     FingerprintVault vault, long seed) {
        Augmenter aug = new Augmenter(seed);
        List<QuestionFingerprint> base = new ArrayList<>();
        for (String q : questions) {
            base.add(vault.fingerprint(TRAINING_BODY, normalizer.normalize(q)));
        }
        List<UnaryOperator<String>> positives = List.of(
                t -> t,
                t -> aug.ocrNoise(t, 0.08),
                aug::shuffleChunks,
                t -> aug.paraphrase(aug.dropWords(t, 0.2)),
                t -> aug.chatWrap(aug.ocrNoise(t, 0.05)),
                aug::hinglish,
                t -> aug.hinglish(aug.dropWords(t, 0.25)),
                t -> aug.ocrNoise(aug.paraphrase(aug.shuffleChunks(aug.dropWords(t, 0.35))), 0.06));

        List<double[]> x = new ArrayList<>();
        List<Integer> y = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            String q = questions.get(i);
            for (UnaryOperator<String> op : positives) {
                x.add(LeakScorer.features(base.get(i), fp(vault, normalizer, op.apply(q))));
                y.add(1);
            }
            for (int k = 0; k < 8; k++) {
                int j = aug.random().nextInt(questions.size());
                if (j == i) {
                    continue;
                }
                String other = k % 2 == 0 ? questions.get(j) : aug.ocrNoise(aug.shuffleChunks(questions.get(j)), 0.05);
                x.add(LeakScorer.features(base.get(i), fp(vault, normalizer, other)));
                y.add(0);
            }
            x.add(LeakScorer.features(base.get(i), fp(vault, normalizer, aug.chatter())));
            y.add(0);
        }
        LogisticRegression lr = new LogisticRegression(3);
        lr.fit(x, y, 3000, 1.0, 1e-4);
        return new TrainedModel(new LeakScorer(lr), lr.accuracy(x, y), x.size());
    }

    private static QuestionFingerprint fp(FingerprintVault vault, TextNormalizer n, String text) {
        return vault.fingerprint(TRAINING_BODY, n.normalize(text));
    }
}
