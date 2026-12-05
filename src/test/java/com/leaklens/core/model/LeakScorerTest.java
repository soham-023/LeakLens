package com.leaklens.core.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leaklens.config.CoreConfig;
import com.leaklens.core.hash.MinHasher;
import com.leaklens.core.text.TextNormalizer;
import com.leaklens.core.vault.FingerprintVault;
import com.leaklens.core.vault.QuestionFingerprint;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Evaluates the trained scorer on the bundled SYNTHETIC paper and leak variants. */
class LeakScorerTest {

    private static final String BODY = "DEMO-BOARD";
    private static final ObjectMapper M = new ObjectMapper();
    private static TextNormalizer normalizer;
    private static FingerprintVault vault;
    private static ModelTrainer.TrainedModel model;
    private static List<QuestionFingerprint> paper;

    @BeforeAll
    static void setUp() throws IOException {
        normalizer = new TextNormalizer();
        vault = new FingerprintVault("test-master-secret-0123456789", new MinHasher(128, 0x1EA41E45L));
        model = ModelTrainer.train(CoreConfig.loadTrainingQuestions(), normalizer, vault, 42);
        paper = new ArrayList<>();
        for (JsonNode q : resource("/synthetic/sample-paper.json").get("questions")) {
            paper.add(vault.fingerprint(BODY, normalizer.normalize(q.asText())));
        }
    }

    static JsonNode resource(String path) throws IOException {
        return M.readTree(LeakScorerTest.class.getResourceAsStream(path));
    }

    static Stream<Arguments> variants() throws IOException {
        List<Arguments> out = new ArrayList<>();
        for (JsonNode v : resource("/synthetic/leak-variants.json").get("variants")) {
            out.add(Arguments.of(v.get("type").asText(), v.get("target").asInt(), v.get("text").asText()));
        }
        return out.stream();
    }

    static Stream<String> negatives() throws IOException {
        List<String> out = new ArrayList<>();
        resource("/synthetic/leak-variants.json").get("negatives").forEach(n -> out.add(n.asText()));
        return out.stream();
    }

    @Test
    void modelTrainsWellOnSyntheticPairs() {
        assertThat(model.trainingAccuracy()).isGreaterThan(0.95);
        assertThat(java.util.Arrays.stream(model.scorer().model().weights()).allMatch(w -> w > 0)).isTrue();
    }

    @ParameterizedTest(name = "[{index}] {0} variant of Q{1} is flagged")
    @MethodSource("variants")
    void flagsEveryLeakVariantAgainstTheRightQuestion(String type, int target, String text) {
        QuestionFingerprint suspicious = vault.fingerprint(BODY, normalizer.normalize(text));
        ScoreResult r = model.scorer().score(paper.get(target), suspicious);
        assertThat(r.probability()).as("%s p", type).isGreaterThanOrEqualTo(0.5);
        assertThat(r.firedSignals()).isNotEmpty();
        for (int i = 0; i < paper.size(); i++) {
            if (i != target) {
                assertThat(model.scorer().score(paper.get(i), suspicious).probability())
                        .as("cross-match Q%d", i + 1).isLessThan(r.probability());
            }
        }
    }

    @ParameterizedTest(name = "[{index}] negative passes")
    @MethodSource("negatives")
    void passesUnrelatedNegatives(String text) {
        QuestionFingerprint suspicious = vault.fingerprint(BODY, normalizer.normalize(text));
        for (QuestionFingerprint q : paper) {
            assertThat(model.scorer().score(q, suspicious).probability()).isLessThan(0.5);
        }
    }
}
