package com.leaklens.core.vault;

import com.leaklens.core.hash.MinHasher;
import com.leaklens.core.hash.SimHasher;
import com.leaklens.core.text.NormalizedText;
import com.leaklens.core.text.Shingler;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Produces keyed fingerprints. Each exam body gets its own 256-bit key derived from a
 * master secret: {@code K_body = HMAC-SHA256(master, "leaklens/v1/" + examBody)}.
 * Every shingle, word feature and number is replaced by the first 8 bytes of
 * {@code HMAC-SHA256(K_body, feature)} before MinHash / SimHash, so a leaked fingerprint
 * database cannot be dictionary-attacked without the key, and fingerprints from two
 * exam bodies cannot be linked to each other.
 */
public final class FingerprintVault {

    private static final String ALG = "HmacSHA256";

    private final byte[] masterSecret;
    private final MinHasher minHasher;

    public FingerprintVault(String masterSecret, MinHasher minHasher) {
        if (masterSecret == null || masterSecret.length() < 16) {
            throw new IllegalArgumentException("master secret must be at least 16 characters");
        }
        this.masterSecret = masterSecret.getBytes(StandardCharsets.UTF_8);
        this.minHasher = minHasher;
    }

    public MinHasher minHasher() {
        return minHasher;
    }

    public QuestionFingerprint fingerprint(String examBody, NormalizedText text) {
        Mac mac = macFor(examBody);
        Set<String> shingles = Shingler.minhashFeatures(text);
        List<Long> hashed = new ArrayList<>(shingles.size());
        for (String s : shingles) {
            hashed.add(keyed(mac, s));
        }
        long[] sig = minHasher.signature(hashed);

        Map<Long, Integer> weighted = new HashMap<>();
        for (String k : text.keys()) {
            weighted.merge(keyed(mac, "u:" + k), 2, Integer::sum);
        }
        for (String b : Shingler.wordShingles(text.keys(), 2)) {
            weighted.merge(keyed(mac, b), 1, Integer::sum);
        }
        for (String n : text.numbers()) {
            weighted.merge(keyed(mac, "n:" + n), 2, Integer::sum);
        }
        long sim = SimHasher.simhash(weighted);

        Set<Long> nums = new HashSet<>();
        for (String n : text.numbers()) {
            nums.add(keyed(mac, "n:" + n));
        }
        return new QuestionFingerprint(sig, sim, Set.copyOf(nums), shingles.size());
    }

    byte[] deriveKey(String examBody) {
        try {
            Mac m = Mac.getInstance(ALG);
            m.init(new SecretKeySpec(masterSecret, ALG));
            return m.doFinal(("leaklens/v1/" + examBody.trim().toUpperCase()).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private Mac macFor(String examBody) {
        try {
            Mac m = Mac.getInstance(ALG);
            m.init(new SecretKeySpec(deriveKey(examBody), ALG));
            return m;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static long keyed(Mac mac, String feature) {
        byte[] out = mac.doFinal(feature.getBytes(StandardCharsets.UTF_8));
        return ByteBuffer.wrap(out, 0, 8).getLong();
    }
}
