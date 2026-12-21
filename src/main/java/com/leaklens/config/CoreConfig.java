package com.leaklens.config;

import com.leaklens.core.hash.MinHasher;
import com.leaklens.core.model.ModelTrainer;
import com.leaklens.core.text.TextNormalizer;
import com.leaklens.core.vault.FingerprintVault;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@Configuration
public class CoreConfig {

    private static final Logger log = LoggerFactory.getLogger(CoreConfig.class);

    /** Prefix of the placeholder secret shipped in application.yml for local runs. */
    static final String DEV_SECRET_PREFIX = "dev-only";

    @Bean
    public TextNormalizer textNormalizer() {
        return new TextNormalizer();
    }

    @Bean
    public FingerprintVault fingerprintVault(LeakLensProperties props) {
        if (isDevSecret(props.masterSecret())) {
            log.warn("LeakLens is running with the built-in development master secret. "
                    + "Set LEAKLENS_MASTER_SECRET before registering real papers: fingerprints are keyed by it "
                    + "and cannot be re-keyed later.");
        }
        // fixed MinHash seed: signatures must stay comparable across restarts
        return new FingerprintVault(props.masterSecret(), new MinHasher(props.minhashSize(), 0x1EA41E45L));
    }

    /** Trains the logistic combiner at startup on bundled synthetic data (takes well under a second). */
    @Bean
    public ModelTrainer.TrainedModel trainedModel(TextNormalizer normalizer, FingerprintVault vault,
                                                  LeakLensProperties props) throws IOException {
        List<String> questions = loadTrainingQuestions();
        ModelTrainer.TrainedModel m = ModelTrainer.train(questions, normalizer, vault, props.modelSeed());

        log.info("Leak model trained on {} synthetic pairs, accuracy={}, weights={}, bias={}",
                m.examples(), m.trainingAccuracy(), Arrays.toString(m.scorer().model().weights()),
                m.scorer().model().bias());
        return m;
    }

    static boolean isDevSecret(String secret) {
        return secret != null && secret.startsWith(DEV_SECRET_PREFIX);
    }

    public static List<String> loadTrainingQuestions() throws IOException {
        try (InputStream in = CoreConfig.class.getResourceAsStream("/synthetic/training-questions.txt")) {
            if (in == null) {
                throw new IllegalStateException("missing synthetic/training-questions.txt");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .map(String::trim).filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
        }
    }
}
