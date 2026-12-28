package com.leaklens.service;

import com.leaklens.core.hash.LshIndex;
import com.leaklens.core.vault.QuestionFingerprint;
import com.leaklens.persistence.StoredPaper;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** In-memory LSH index over all registered question fingerprints, rebuilt from the DB on startup. */
public class FingerprintIndex {

    public record QuestionRef(String paperId, int index) {
    }

    private final Map<String, StoredPaper> papers = new ConcurrentHashMap<>();
    private final LshIndex<QuestionRef> lsh;

    public FingerprintIndex(int bands, int rows) {
        this.lsh = new LshIndex<>(bands, rows);
    }

    public void add(StoredPaper paper) {
        papers.put(paper.id(), paper);
        for (int i = 0; i < paper.fingerprints().size(); i++) {
            lsh.add(new QuestionRef(paper.id(), i), paper.fingerprints().get(i).minhash());
        }
    }

    public Set<QuestionRef> lshCandidates(long[] signature) {
        return lsh.candidates(signature);
    }

    public Set<String> examBodies() {
        return papers.values().stream().map(StoredPaper::examBody).collect(Collectors.toSet());
    }

    public Collection<StoredPaper> papers() {
        return papers.values();
    }

    public StoredPaper paper(String id) {
        return papers.get(id);
    }

    /**
     * The fingerprint a ref points at.
     *
     * @throws PaperNotFoundException   when the ref names a paper that is not in the index
     * @throws IllegalArgumentException when the question index is outside the paper
     */
    public QuestionFingerprint fingerprint(QuestionRef ref) {
        StoredPaper paper = papers.get(ref.paperId());
        if (paper == null) {
            throw new PaperNotFoundException(ref.paperId());
        }
        List<QuestionFingerprint> fps = paper.fingerprints();
        if (ref.index() < 0 || ref.index() >= fps.size()) {
            throw new IllegalArgumentException("paper " + ref.paperId() + " has " + fps.size()
                    + " questions; no question at index " + ref.index());
        }
        return fps.get(ref.index());
    }

    public int questionCount() {
        return papers.values().stream().mapToInt(p -> p.fingerprints().size()).sum();
    }

    /** Every question ref of every paper registered under {@code examBody}, in paper/question order. */
    public List<QuestionRef> refsFor(String examBody) {
        List<QuestionRef> out = new java.util.ArrayList<>();
        for (StoredPaper p : papers.values()) {
            if (p.examBody().equals(examBody)) {
                for (int i = 0; i < p.fingerprints().size(); i++) {
                    out.add(new QuestionRef(p.id(), i));
                }
            }
        }
        return out;
    }

    public double lshThreshold() {
        return lsh.threshold();
    }
}
