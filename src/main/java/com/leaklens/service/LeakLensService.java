package com.leaklens.service;

import com.leaklens.config.LeakLensProperties;
import com.leaklens.core.alert.AlertPolicy;
import com.leaklens.core.alert.Severity;
import com.leaklens.core.model.LeakScorer;
import com.leaklens.core.model.ModelTrainer;
import com.leaklens.core.model.ScoreResult;
import com.leaklens.core.text.TextNormalizer;
import com.leaklens.core.vault.FingerprintVault;
import com.leaklens.core.vault.QuestionFingerprint;
import com.leaklens.persistence.AlertRecord;
import com.leaklens.persistence.FingerprintRepository;
import com.leaklens.persistence.StoredPaper;
import com.leaklens.web.Dtos.AlertView;
import com.leaklens.web.Dtos.PaperSummary;
import com.leaklens.web.Dtos.PaperVerdict;
import com.leaklens.web.Dtos.QuestionMatch;
import com.leaklens.web.Dtos.RegisterPaperRequest;
import com.leaklens.web.Dtos.RegisterPaperResponse;
import com.leaklens.web.Dtos.ScanRequest;
import com.leaklens.web.Dtos.ScanResponse;
import com.leaklens.web.Dtos.StatsResponse;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

@Service
public class LeakLensService {

    /** Logs ids, counts and scores only; question text and scanned text are never logged. */
    private static final Logger log = LoggerFactory.getLogger(LeakLensService.class);

    /** Splits forwarded messages into question-sized segments. */
    private static final Pattern SEGMENT_SPLIT =
            Pattern.compile("\\n\\s*\\n|\\n(?=\\s*(?:Q(?:uestion)?\\.?\\s*)?\\d{1,3}\\s*[.)]\\s)");

    /** Upper bound on segments scored per scan, so one huge paste cannot monopolise the CPU. */
    static final int MAX_SEGMENTS = 200;

    /** Questions that must match before a paper alerts, when the exam body does not say. */
    static final int DEFAULT_MIN_MATCHES = 2;

    /** Most alerts a single {@code GET /api/alerts} call returns. */
    static final int MAX_ALERT_LIMIT = 500;

    private final TextNormalizer normalizer;
    private final FingerprintVault vault;
    private final LeakScorer scorer;
    private final ModelTrainer.TrainedModel trained;
    private final FingerprintRepository repository;
    private final LeakLensProperties props;
    private final FingerprintIndex index;
    private final AtomicLong scans = new AtomicLong();

    public LeakLensService(TextNormalizer normalizer, FingerprintVault vault, ModelTrainer.TrainedModel trained,
                           FingerprintRepository repository, LeakLensProperties props) {
        this.normalizer = normalizer;
        this.vault = vault;
        this.trained = trained;
        this.scorer = trained.scorer();
        this.repository = repository;
        this.props = props;
        this.index = new FingerprintIndex(props.lshBands(), props.lshRows());
    }

    @PostConstruct
    void loadIndex() {
        repository.findAll().forEach(index::add);
        log.info("Fingerprint index loaded: {} papers, {} questions", index.papers().size(), index.questionCount());
    }

    public RegisterPaperResponse register(RegisterPaperRequest req) {
        String body = req.examBody().trim().toUpperCase(Locale.ROOT);
        List<QuestionFingerprint> fps = new ArrayList<>();
        Map<String, Integer> seen = new HashMap<>();
        for (int i = 0; i < req.questions().size(); i++) {
            var norm = normalizer.normalize(req.questions().get(i));
            if (norm.isEmpty()) {
                throw new IllegalArgumentException("question " + (i + 1) + " has no usable content after normalisation");
            }
            String key = norm.canonical() + "|" + new java.util.TreeSet<>(norm.numbers());
            Integer first = seen.putIfAbsent(key, i + 1);
            if (first != null) {
                throw new IllegalArgumentException("question " + (i + 1) + " duplicates question " + first
                        + " after normalisation; register each question once");
            }
            fps.add(vault.fingerprint(body, norm));
        }
        int k = req.minMatches() == null ? Math.min(DEFAULT_MIN_MATCHES, fps.size()) : Math.min(req.minMatches(), fps.size());
        StoredPaper paper = new StoredPaper(UUID.randomUUID().toString(), body, req.title().trim(), k,
                Instant.now(), List.copyOf(fps));
        repository.save(paper);
        index.add(paper);
        log.info("Registered paper {} for {} ({} questions, alert at {})", paper.id(), body, fps.size(), k);
        // the plaintext questions go out of scope here; nothing but fingerprints was persisted
        return new RegisterPaperResponse(paper.id(), body, fps.size(), k,
                "keyed fingerprints only (MinHash " + vault.minHasher().size() + " slots, SimHash 64-bit, HMAC'd numbers)");
    }

    /** Registered papers, newest first, optionally limited to one exam body. */
    public List<PaperSummary> papers(String examBody) {
        String body = examBody == null || examBody.isBlank() ? null : examBody.trim().toUpperCase(Locale.ROOT);
        return index.papers().stream()
                .filter(p -> body == null || p.examBody().equals(body))
                .sorted(Comparator.comparing(StoredPaper::createdAt).reversed())
                .map(LeakLensService::summary)
                .toList();
    }

    public PaperSummary paper(String paperId) {
        StoredPaper p = index.paper(paperId);
        if (p == null) {
            throw new PaperNotFoundException(paperId);
        }
        return summary(p);
    }

    static PaperSummary summary(StoredPaper p) {
        return new PaperSummary(p.id(), p.examBody(), p.title(), p.fingerprints().size(), p.minMatches(),
                p.createdAt());
    }

    public ScanResponse scan(ScanRequest req) {
        long started = System.nanoTime();
        scans.incrementAndGet();
        List<String> segments = segments(req.text());
        boolean exhaustive = index.questionCount() <= props.exhaustiveLimit();
        double threshold = req.threshold() == null ? props.leakThreshold() : req.threshold();

        Map<FingerprintIndex.QuestionRef, ScoreResult> best = new HashMap<>();
        for (String body : index.examBodies()) {
            List<QuestionFingerprint> segFps = segments.stream()
                    .map(s -> vault.fingerprint(body, normalizer.normalize(s))).toList();
            Set<FingerprintIndex.QuestionRef> candidates = candidates(body, segFps, exhaustive);
            for (FingerprintIndex.QuestionRef ref : candidates) {
                StoredPaper p = index.paper(ref.paperId());
                if (!p.examBody().equals(body)) {
                    continue; // fingerprints under another body's key are not comparable
                }
                QuestionFingerprint qf = index.fingerprint(ref);
                for (QuestionFingerprint sf : segFps) {
                    ScoreResult r = scorer.score(qf, sf);
                    best.merge(ref, r, (a, b) -> a.probability() >= b.probability() ? a : b);
                }
            }
        }

        List<QuestionMatch> matches = new ArrayList<>();
        Map<String, List<QuestionMatch>> byPaper = new LinkedHashMap<>();
        best.entrySet().stream()
                .filter(e -> e.getValue().isLeak(threshold))
                .sorted(Comparator.comparingDouble((Map.Entry<FingerprintIndex.QuestionRef, ScoreResult> e) -> -e.getValue().probability()))
                .forEach(e -> {
                    ScoreResult r = e.getValue();
                    QuestionMatch m = new QuestionMatch(e.getKey().paperId(), "Q" + (e.getKey().index() + 1),
                            r.probability(), r.jaccard(), r.simhash(), r.numericOverlap(), r.firedSignals());
                    matches.add(m);
                    byPaper.computeIfAbsent(m.paperId(), x -> new ArrayList<>()).add(m);
                });

        List<PaperVerdict> verdicts = new ArrayList<>();
        for (var e : byPaper.entrySet()) {
            StoredPaper p = index.paper(e.getKey());
            int matched = e.getValue().size();
            Severity sev = AlertPolicy.evaluate(matched, p.fingerprints().size(), p.minMatches());
            double maxP = e.getValue().stream().mapToDouble(QuestionMatch::probability).max().orElse(0);
            if (sev.isAlert()) {
                log.warn("Leak alert {} on paper {} ({}): {} of {} questions matched, max p={}, source={}",
                        sev, p.id(), p.examBody(), matched, p.fingerprints().size(), round3(maxP), req.source());
                repository.saveAlert(new AlertRecord(0, p.id(), p.examBody(), sev.name(), matched,
                        p.fingerprints().size(), maxP, req.source(), Instant.now()));
            }
            verdicts.add(new PaperVerdict(p.id(), p.examBody(), p.title(), matched, p.fingerprints().size(),
                    p.minMatches(), sev.name(), sev.isAlert()));
        }
        long tookMs = (System.nanoTime() - started) / 1_000_000;
        log.debug("Scan of {} segments ({} mode) found {} matches across {} papers in {} ms", segments.size(),
                exhaustive ? "lsh+exhaustive" : "lsh", matches.size(), verdicts.size(), tookMs);
        return new ScanResponse(UUID.randomUUID().toString(), segments.size(),
                exhaustive ? "lsh+exhaustive" : "lsh", matches, verdicts, explain(matches, verdicts),
                tookMs, threshold);
    }

    /** LSH candidates for the segments, plus every question of {@code body} when the index is small. */
    private Set<FingerprintIndex.QuestionRef> candidates(String body, List<QuestionFingerprint> segFps,
                                                         boolean exhaustive) {
        Set<FingerprintIndex.QuestionRef> out = new HashSet<>();
        for (QuestionFingerprint sf : segFps) {
            out.addAll(index.lshCandidates(sf.minhash()));
        }
        if (exhaustive) {
            out.addAll(index.refsFor(body));
        }
        return out;
    }

    public List<AlertView> alerts(int limit) {
        return alerts(limit, null);
    }

    /**
     * Newest alerts first. {@code minSeverity} (case-insensitive, e.g. "high") keeps only alerts at or above
     * that level; null or blank returns every alert.
     */
    public List<AlertView> alerts(int limit, String minSeverity) {
        return alerts(limit, 0, minSeverity);
    }

    /**
     * One page of alerts, newest first. {@code offset} skips that many of the newest matching alerts, so
     * {@code (limit=50, offset=50)} is the second page.
     */
    public List<AlertView> alerts(int limit, int offset, String minSeverity) {
        if (offset < 0) {
            throw new IllegalArgumentException("offset must not be negative (got " + offset + ")");
        }
        List<String> severities = List.of();
        if (minSeverity != null && !minSeverity.isBlank()) {
            Severity min;
            try {
                min = Severity.valueOf(minSeverity.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("unknown severity '" + minSeverity + "'; expected one of "
                        + Arrays.toString(Severity.values()));
            }
            severities = Arrays.stream(Severity.values()).filter(s -> s.compareTo(min) >= 0).map(Enum::name).toList();
        }
        return repository.findAlerts(Math.max(1, Math.min(limit, MAX_ALERT_LIMIT)), offset, severities).stream()
                .map(a -> new AlertView(a.id(), a.paperId(), a.examBody(), a.severity(), a.matched(), a.total(),
                        a.maxProbability(), a.source(), a.createdAt()))
                .toList();
    }

    public StatsResponse stats() {
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("type", "logistic regression over [minhash_jaccard, simhash_similarity, numeric_overlap]");
        model.put("weights", Arrays.stream(scorer.model().weights()).map(LeakLensService::round3).boxed().toList());
        model.put("bias", round3(scorer.model().bias()));
        model.put("trainingExamples", trained.examples());
        model.put("trainingAccuracy", round3(trained.trainingAccuracy()));
        model.put("trainingData", "synthetic");
        model.put("leakThreshold", props.leakThreshold());
        Map<String, Object> lsh = new LinkedHashMap<>();
        lsh.put("bands", props.lshBands());
        lsh.put("rows", props.lshRows());
        lsh.put("approxThreshold", round3(index.lshThreshold()));
        lsh.put("exhaustiveFallback", index.questionCount() <= props.exhaustiveLimit());
        return new StatsResponse(index.papers().size(), index.questionCount(), scans.get(), repository.countAlerts(),
                model, lsh, "plaintext questions are never stored; only HMAC-keyed MinHash/SimHash/number fingerprints");
    }

    /** Rounds to three decimals for display in stats. */
    static double round3(double v) {
        return Math.round(v * 1000) / 1000.0;
    }

    static List<String> segments(String text) {
        List<String> out = new ArrayList<>();
        for (String s : SEGMENT_SPLIT.split(text)) {
            if (!s.isBlank()) {
                out.add(s.trim());
                if (out.size() == MAX_SEGMENTS) {
                    break; // the whole message is still scored below, so nothing is silently ignored
                }
            }
        }
        if (out.size() > 1) {
            out.add(text); // whole message too, in case a question spans segments
        }
        if (out.isEmpty()) {
            out.add(text);
        }
        return out;
    }

    private static String explain(List<QuestionMatch> matches, List<PaperVerdict> verdicts) {
        if (matches.isEmpty()) {
            return "No registered question matched above the leak threshold.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(matches.size()).append(" question(s) matched. ");
        for (PaperVerdict v : verdicts) {
            sb.append(String.format(Locale.ROOT, "Paper %s: %d of %d questions matched (alert at %d) -> %s. ",
                    v.paperId(), v.matched(), v.total(), v.minMatches(), v.severity()));
        }
        QuestionMatch top = matches.get(0);
        sb.append(String.format(Locale.ROOT, "Strongest: %s p=%.2f via %s.", top.questionLabel(), top.probability(),
                top.signals().isEmpty() ? "combined weak signals" : String.join("; ", top.signals())));
        return sb.toString().trim();
    }
}
