package com.leaklens.service;

import com.leaklens.config.CoreConfig;
import com.leaklens.config.LeakLensProperties;
import com.leaklens.core.hash.MinHasher;
import com.leaklens.core.model.ModelTrainer;
import com.leaklens.core.text.TextNormalizer;
import com.leaklens.core.vault.FingerprintVault;
import com.leaklens.persistence.AlertRecord;
import com.leaklens.persistence.FingerprintRepository;
import com.leaklens.persistence.StoredPaper;
import com.leaklens.web.Dtos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Service-level behaviour with the real AI core and a mocked repository (no Spring context). */
class LeakLensServiceTest {

    static final LeakLensProperties PROPS =
            new LeakLensProperties("dev-only-unit-test-secret-0123", 128, 32, 4, 0.5, 5000, false, 42);
    static TextNormalizer normalizer;
    static FingerprintVault vault;
    static ModelTrainer.TrainedModel trained;

    FingerprintRepository repository;
    LeakLensService service;

    static final String Q1 = "A train covers 180 km in 3 hours. What is its average speed in km per hour?";
    static final String Q2 = "Which gas is released when zinc reacts with dilute hydrochloric acid?";
    static final String Q3 = "State the SI unit of electric charge and define one coulomb.";

    @BeforeAll
    static void trainOnce() throws Exception {
        normalizer = new TextNormalizer();
        vault = new FingerprintVault(PROPS.masterSecret(), new MinHasher(PROPS.minhashSize(), 0x1EA41E45L));
        trained = ModelTrainer.train(CoreConfig.loadTrainingQuestions(), normalizer, vault, PROPS.modelSeed());
    }

    @BeforeEach
    void setUp() {
        repository = mock(FingerprintRepository.class);
        when(repository.findAll()).thenReturn(List.of());
        service = new LeakLensService(normalizer, vault, trained, repository, PROPS);
        service.loadIndex();
    }

    private Dtos.RegisterPaperResponse register(String body, Integer k, String... questions) {
        return service.register(new Dtos.RegisterPaperRequest(body, " Mock paper ", List.of(questions), k));
    }

    @Test
    void registerNormalisesBodyAndTitleAndPersistsFingerprints() {
        Dtos.RegisterPaperResponse r = register("  neet-demo ", null, Q1, Q2, Q3);
        assertThat(r.examBody()).isEqualTo("NEET-DEMO");
        assertThat(r.questionCount()).isEqualTo(3);
        assertThat(r.minMatches()).isEqualTo(LeakLensService.DEFAULT_MIN_MATCHES);

        ArgumentCaptor<StoredPaper> saved = ArgumentCaptor.forClass(StoredPaper.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().title()).isEqualTo("Mock paper");
        assertThat(saved.getValue().fingerprints()).hasSize(3);
        assertThat(service.paper(r.paperId()).questionCount()).isEqualTo(3);
    }

    @Test
    void minMatchesIsCappedAtQuestionCount() {
        assertThat(register("demo", 9, Q1, Q2).minMatches()).isEqualTo(2);
        assertThat(register("demo", null, Q1).minMatches()).isEqualTo(1);
    }

    @Test
    void papersFiltersByExamBodyCaseInsensitively() {
        register("board-a", null, Q1, Q2);
        register("board-b", null, Q3);
        assertThat(service.papers(null)).hasSize(2);
        assertThat(service.papers("  ")).hasSize(2);
        assertThat(service.papers("board-a")).singleElement()
                .satisfies(p -> assertThat(p.examBody()).isEqualTo("BOARD-A"));
        assertThat(service.papers("unknown")).isEmpty();
    }

    @Test
    void unknownPaperRaisesNotFound() {
        assertThatThrownBy(() -> service.paper("missing")).isInstanceOf(PaperNotFoundException.class);
    }

    @Test
    void scanFindsRegisteredQuestionAndSavesAlertWhenKIsReached() {
        Dtos.RegisterPaperResponse r = register("demo", 2, Q1, Q2, Q3);
        Dtos.ScanResponse res = service.scan(new Dtos.ScanRequest(Q1 + "\n\n" + Q2, "test-forward"));

        assertThat(res.matches()).extracting(Dtos.QuestionMatch::questionLabel).contains("Q1", "Q2");
        assertThat(res.papers()).singleElement().satisfies(v -> {
            assertThat(v.paperId()).isEqualTo(r.paperId());
            assertThat(v.alertRaised()).isTrue();
        });
        ArgumentCaptor<AlertRecord> alert = ArgumentCaptor.forClass(AlertRecord.class);
        verify(repository).saveAlert(alert.capture());
        assertThat(alert.getValue().source()).isEqualTo("test-forward");
        assertThat(alert.getValue().paperId()).isEqualTo(r.paperId());
    }

    @Test
    void scanOfUnrelatedTextHasNoMatches() {
        register("demo", 2, Q1, Q2, Q3);
        Dtos.ScanResponse res = service.scan(new Dtos.ScanRequest("good morning everyone, see you at lunch", null));
        assertThat(res.matches()).isEmpty();
        assertThat(res.explanation()).startsWith("No registered question matched");
    }

    @Test
    void alertsExpandMinSeverityAndClampLimit() {
        when(repository.findAlerts(anyInt(), anyInt(), anyList())).thenReturn(List.of(
                new AlertRecord(7, "p", "DEMO", "HIGH", 3, 8, 0.9, "tg", Instant.EPOCH)));
        assertThat(service.alerts(10_000, "high")).singleElement()
                .satisfies(a -> assertThat(a.id()).isEqualTo(7));
        verify(repository).findAlerts(LeakLensService.MAX_ALERT_LIMIT, 0, List.of("HIGH", "CRITICAL"));

        service.alerts(0, null);
        verify(repository).findAlerts(eq(1), eq(0), eq(List.of()));
    }

    @Test
    void unknownSeverityListsTheValidOnes() {
        assertThatThrownBy(() -> service.alerts(10, "urgent"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("urgent").hasMessageContaining("CRITICAL");
    }

    @Test
    void statsReportIndexSizeAndScans() {
        register("demo", null, Q1, Q2);
        service.scan(new Dtos.ScanRequest("hello", null));
        Dtos.StatsResponse stats = service.stats();
        assertThat(stats.papers()).isEqualTo(1);
        assertThat(stats.questions()).isEqualTo(2);
        assertThat(stats.scans()).isEqualTo(1);
        assertThat(stats.model()).containsEntry("trainingData", "synthetic");
        assertThat(stats.lsh()).containsEntry("bands", 32);
        verify(repository, org.mockito.Mockito.never()).saveAlert(any());
    }

    @Test
    void emptyQuestionIsRejectedByPosition() {
        assertThatThrownBy(() -> register("demo", null, Q1, "(a) (b) ?? !!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("question 2 has no usable content");
    }

    @Test
    void duplicateQuestionsAreRejectedWithBothPositions() {
        assertThatThrownBy(() -> register("demo", null, Q1, Q2, Q1.toUpperCase()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("question 3 duplicates question 1");
        verify(repository, org.mockito.Mockito.never()).save(any());
    }

    @Test
    void questionsDifferingOnlyInNumbersAreNotDuplicates() {
        assertThat(register("demo", null,
                "A train covers 180 km in 3 hours. Find its speed.",
                "A train covers 240 km in 4 hours. Find its speed.").questionCount()).isEqualTo(2);
    }

    @Test
    void alertsPageWithOffsetAndRejectNegativeOffset() {
        service.alerts(25, 50, "medium");
        verify(repository).findAlerts(25, 50, List.of("MEDIUM", "HIGH", "CRITICAL"));
        assertThatThrownBy(() -> service.alerts(25, -5, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("offset");
    }

    @Test
    void perScanThresholdOverridesTheConfiguredOne() {
        register("demo", 2, Q1, Q2, Q3);
        String partial = "A train covers 180 km. What is its speed?";
        Dtos.ScanResponse strict = service.scan(new Dtos.ScanRequest(partial, null, 0.999999));
        Dtos.ScanResponse lenient = service.scan(new Dtos.ScanRequest(partial, null, 0.000001));
        assertThat(strict.threshold()).isEqualTo(0.999999);
        assertThat(lenient.matches().size()).isGreaterThanOrEqualTo(strict.matches().size());
        assertThat(lenient.matches()).isNotEmpty();
        assertThat(service.scan(new Dtos.ScanRequest(partial, null)).threshold()).isEqualTo(PROPS.leakThreshold());
    }
}
