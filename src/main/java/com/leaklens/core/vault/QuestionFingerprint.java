package com.leaklens.core.vault;

import java.util.Set;

/**
 * Irreversible, keyed fingerprint of one sealed question. Contains no plaintext:
 * every feature was passed through HMAC-SHA256 with the exam body's key before
 * being minhashed / simhashed.
 *
 * @param minhash        MinHash signature over keyed shingle hashes
 * @param simhash        64-bit SimHash over keyed word features
 * @param numberHashes   keyed hashes of numeric tokens
 * @param featureCount   number of distinct shingles (size hint only)
 */
public record QuestionFingerprint(long[] minhash, long simhash, Set<Long> numberHashes, int featureCount) {
}
