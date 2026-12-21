package com.leaklens.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CoreConfigTest {

    @Test
    void recognisesBundledDevSecret() {
        assertThat(CoreConfig.isDevSecret("dev-only-change-me-0123456789abcdef")).isTrue();
        assertThat(CoreConfig.isDevSecret("a-real-production-secret-value")).isFalse();
        assertThat(CoreConfig.isDevSecret(null)).isFalse();
    }

    @Test
    void trainingQuestionsAreBundledAndSkipComments() throws Exception {
        var questions = CoreConfig.loadTrainingQuestions();
        assertThat(questions).isNotEmpty();
        assertThat(questions).noneMatch(q -> q.startsWith("#") || q.isBlank());
    }
}
