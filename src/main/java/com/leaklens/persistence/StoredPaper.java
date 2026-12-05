package com.leaklens.persistence;

import com.leaklens.core.vault.QuestionFingerprint;

import java.time.Instant;
import java.util.List;

public record StoredPaper(String id, String examBody, String title, int minMatches, Instant createdAt,
                          List<QuestionFingerprint> fingerprints) {
}
