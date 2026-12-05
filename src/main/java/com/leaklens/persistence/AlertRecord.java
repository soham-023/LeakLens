package com.leaklens.persistence;

import java.time.Instant;

public record AlertRecord(long id, String paperId, String examBody, String severity, int matched, int total,
                          double maxProbability, String source, Instant createdAt) {
}
