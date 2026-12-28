package com.leaklens.persistence;

import com.leaklens.core.vault.QuestionFingerprint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.nio.ByteBuffer;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Stores papers as keyed fingerprints only. */
@Repository
public class FingerprintRepository {

    private final JdbcTemplate jdbc;

    public FingerprintRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void save(StoredPaper paper) {
        jdbc.update("INSERT INTO paper(id, exam_body, title, question_count, min_matches, created_at) VALUES (?,?,?,?,?,?)",
                paper.id(), paper.examBody(), paper.title(), paper.fingerprints().size(), paper.minMatches(),
                Timestamp.from(paper.createdAt()));
        List<QuestionFingerprint> fps = paper.fingerprints();
        for (int i = 0; i < fps.size(); i++) {
            QuestionFingerprint fp = fps.get(i);
            jdbc.update("INSERT INTO question_fingerprint(paper_id, q_index, minhash, simhash, number_hashes, feature_count) VALUES (?,?,?,?,?,?)",
                    paper.id(), i, encode(fp.minhash()), fp.simhash(), encodeSet(fp.numberHashes()), fp.featureCount());
        }
    }

    public List<StoredPaper> findAll() {
        Map<String, List<QuestionFingerprint>> byPaper = new LinkedHashMap<>();
        jdbc.query("SELECT paper_id, minhash, simhash, number_hashes, feature_count FROM question_fingerprint ORDER BY paper_id, q_index",
                rs -> {
                    byPaper.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(new QuestionFingerprint(
                            decode(rs.getString(2)), rs.getLong(3), decodeSet(rs.getString(4)), rs.getInt(5)));
                });
        return jdbc.query("SELECT id, exam_body, title, min_matches, created_at FROM paper ORDER BY created_at",
                (rs, n) -> new StoredPaper(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4),
                        rs.getTimestamp(5).toInstant(), List.copyOf(byPaper.getOrDefault(rs.getString(1), List.of()))));
    }

    public long countPapers() {
        Long c = jdbc.queryForObject("SELECT COUNT(*) FROM paper", Long.class);
        return c == null ? 0 : c;
    }

    public void saveAlert(AlertRecord a) {
        jdbc.update("INSERT INTO leak_alert(paper_id, exam_body, severity, matched, total, max_probability, source, created_at) VALUES (?,?,?,?,?,?,?,?)",
                a.paperId(), a.examBody(), a.severity(), a.matched(), a.total(), a.maxProbability(), a.source(),
                Timestamp.from(a.createdAt()));
    }

    public List<AlertRecord> findAlerts(int limit) {
        return findAlerts(limit, List.of());
    }

    /** Newest alerts first; when {@code severities} is non-empty only those severities are returned. */
    public List<AlertRecord> findAlerts(int limit, List<String> severities) {
        return findAlerts(limit, 0, severities);
    }

    /** One page of alerts, newest first, skipping the {@code offset} newest matching alerts. */
    public List<AlertRecord> findAlerts(int limit, int offset, List<String> severities) {
        String where = severities.isEmpty() ? ""
                : " WHERE severity IN (" + String.join(",", Collections.nCopies(severities.size(), "?")) + ")";
        List<Object> args = new ArrayList<>(severities);
        args.add(limit);
        args.add(offset);
        return jdbc.query("SELECT id, paper_id, exam_body, severity, matched, total, max_probability, source, created_at FROM leak_alert"
                        + where + " ORDER BY id DESC LIMIT ? OFFSET ?",
                (rs, n) -> new AlertRecord(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5),
                        rs.getInt(6), rs.getDouble(7), rs.getString(8), rs.getTimestamp(9).toInstant()), args.toArray());
    }

    public long countAlerts() {
        Long c = jdbc.queryForObject("SELECT COUNT(*) FROM leak_alert", Long.class);
        return c == null ? 0 : c;
    }

    /** Every textual value stored in the fingerprint tables; used by privacy tests. */
    public List<String> dumpAllStoredText() {
        List<String> out = new ArrayList<>();
        jdbc.query("SELECT minhash, number_hashes FROM question_fingerprint", rs -> {
            out.add(rs.getString(1));
            out.add(rs.getString(2));
        });
        return out;
    }

    static String encode(long[] sig) {
        ByteBuffer bb = ByteBuffer.allocate(sig.length * 8);
        Arrays.stream(sig).forEach(bb::putLong);
        return Base64.getEncoder().encodeToString(bb.array());
    }

    static long[] decode(String s) {
        ByteBuffer bb = ByteBuffer.wrap(Base64.getDecoder().decode(s));
        long[] out = new long[bb.capacity() / 8];
        for (int i = 0; i < out.length; i++) {
            out[i] = bb.getLong();
        }
        return out;
    }

    static String encodeSet(Set<Long> s) {
        return s.stream().map(Long::toHexString).sorted().collect(Collectors.joining(","));
    }

    static Set<Long> decodeSet(String s) {
        Set<Long> out = new HashSet<>();
        if (s != null && !s.isBlank()) {
            for (String p : s.split(",")) {
                out.add(Long.parseUnsignedLong(p, 16));
            }
        }
        return Set.copyOf(out);
    }
}
