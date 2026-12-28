package com.leaklens.web;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Request / response bodies. No response type carries question text. */
public final class Dtos {

    private Dtos() {
    }

    public record RegisterPaperRequest(
            @NotBlank @Size(max = 64) String examBody,
            @NotBlank @Size(max = 200) String title,
            @NotEmpty @Size(max = 500) List<@NotBlank @Size(max = 5000) String> questions,
            @Min(1) @Max(500) Integer minMatches) {
    }

    public record RegisterPaperResponse(String paperId, String examBody, int questionCount, int minMatches,
                                        String stored) {
    }

    /** Metadata of a registered paper; never includes question text or fingerprints. */
    public record PaperSummary(String paperId, String examBody, String title, int questionCount, int minMatches,
                               Instant createdAt) {
    }

    /**
     * @param threshold optional per-scan leak-probability cut-off in (0, 1); when null the configured
     *                  {@code leaklens.leak-threshold} applies
     */
    public record ScanRequest(@NotBlank @Size(max = 50_000) String text, @Size(max = 200) String source,
                              @DecimalMin(value = "0.0", inclusive = false)
                              @DecimalMax(value = "1.0", inclusive = false) Double threshold) {

        public ScanRequest(String text, String source) {
            this(text, source, null);
        }
    }

    public record QuestionMatch(String paperId, String questionLabel, double probability, double jaccard,
                                double simhash, double numericOverlap, List<String> signals) {
    }

    public record PaperVerdict(String paperId, String examBody, String title, int matched, int total,
                               int minMatches, String severity, boolean alertRaised) {
    }

    public record ScanResponse(String scanId, int segments, String candidateMode, List<QuestionMatch> matches,
                               List<PaperVerdict> papers, String explanation, long tookMs, double threshold) {
    }

    public record AlertView(long id, String paperId, String examBody, String severity, int matched, int total,
                            double maxProbability, String source, Instant createdAt) {
    }

    public record StatsResponse(long papers, long questions, long scans, long alerts,
                                Map<String, Object> model, Map<String, Object> lsh, String privacy) {
    }
}
