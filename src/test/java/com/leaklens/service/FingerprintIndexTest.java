package com.leaklens.service;

import com.leaklens.core.vault.QuestionFingerprint;
import com.leaklens.persistence.StoredPaper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class FingerprintIndexTest {

    private static final int BANDS = 4;
    private static final int ROWS = 2;

    private static QuestionFingerprint fp(long base) {
        long[] sig = LongStream.range(0, BANDS * ROWS).map(i -> base * 1000 + i).toArray();
        return new QuestionFingerprint(sig, base, Set.of(), 10);
    }

    private static StoredPaper paper(String id, String body, QuestionFingerprint... fps) {
        return new StoredPaper(id, body, "t-" + id, 1, Instant.EPOCH, List.of(fps));
    }

    @Test
    void emptyIndexHasNoQuestionsOrBodies() {
        FingerprintIndex index = new FingerprintIndex(BANDS, ROWS);
        assertThat(index.questionCount()).isZero();
        assertThat(index.examBodies()).isEmpty();
        assertThat(index.papers()).isEmpty();
    }

    @Test
    void questionCountSumsAcrossPapers() {
        FingerprintIndex index = new FingerprintIndex(BANDS, ROWS);
        index.add(paper("p1", "A", fp(1), fp(2), fp(3)));
        index.add(paper("p2", "B", fp(4)));
        assertThat(index.questionCount()).isEqualTo(4);
        assertThat(index.examBodies()).containsExactlyInAnyOrder("A", "B");
    }

    @Test
    void fingerprintResolvesRefToTheStoredQuestion() {
        FingerprintIndex index = new FingerprintIndex(BANDS, ROWS);
        QuestionFingerprint second = fp(2);
        index.add(paper("p1", "A", fp(1), second));
        assertThat(index.fingerprint(new FingerprintIndex.QuestionRef("p1", 1))).isSameAs(second);
        assertThat(index.paper("p1").title()).isEqualTo("t-p1");
        assertThat(index.paper("missing")).isNull();
    }

    @Test
    void identicalSignatureIsAnLshCandidate() {
        FingerprintIndex index = new FingerprintIndex(BANDS, ROWS);
        index.add(paper("p1", "A", fp(1), fp(2)));
        assertThat(index.lshCandidates(fp(2).minhash()))
                .containsExactly(new FingerprintIndex.QuestionRef("p1", 1));
        assertThat(index.lshCandidates(fp(99).minhash())).isEmpty();
    }

    @Test
    void lshThresholdFollowsBandsAndRows() {
        assertThat(new FingerprintIndex(32, 4).lshThreshold()).isCloseTo(Math.pow(1.0 / 32, 1.0 / 4), within(1e-12));
    }

    @Test
    void fingerprintOfUnknownPaperOrIndexFailsClearly() {
        FingerprintIndex index = new FingerprintIndex(BANDS, ROWS);
        index.add(paper("p1", "A", fp(1)));
        assertThatThrownBy(() -> index.fingerprint(new FingerprintIndex.QuestionRef("nope", 0)))
                .isInstanceOf(PaperNotFoundException.class).hasMessageContaining("nope");
        assertThatThrownBy(() -> index.fingerprint(new FingerprintIndex.QuestionRef("p1", 1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("no question at index 1");
        assertThatThrownBy(() -> index.fingerprint(new FingerprintIndex.QuestionRef("p1", -1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refsForListsOnlyThatExamBodysQuestions() {
        FingerprintIndex index = new FingerprintIndex(BANDS, ROWS);
        index.add(paper("p1", "A", fp(1), fp(2)));
        index.add(paper("p2", "B", fp(3)));
        assertThat(index.refsFor("A")).containsExactlyInAnyOrder(
                new FingerprintIndex.QuestionRef("p1", 0), new FingerprintIndex.QuestionRef("p1", 1));
        assertThat(index.refsFor("B")).containsExactly(new FingerprintIndex.QuestionRef("p2", 0));
        assertThat(index.refsFor("C")).isEmpty();
    }
}
