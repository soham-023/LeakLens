package com.leaklens.core.vault;

import com.leaklens.core.hash.MinHasher;
import com.leaklens.core.text.NormalizedText;
import com.leaklens.core.text.TextNormalizer;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FingerprintVaultTest {

    private static final String Q = "A convex lens has a focal length of 15 cm. Where is the image formed?";
    private final TextNormalizer n = new TextNormalizer();
    private final MinHasher mh = new MinHasher(128, 1);

    @Test
    void differentExamBodiesGetUnlinkableFingerprints() {
        FingerprintVault v = new FingerprintVault("master-secret-abcdefghijkl", mh);
        NormalizedText t = n.normalize(Q);
        QuestionFingerprint a = v.fingerprint("NEET-BOARD", t);
        QuestionFingerprint b = v.fingerprint("STATE-BOARD", t);
        assertThat(MinHasher.estimateJaccard(a.minhash(), b.minhash())).isLessThan(0.1);
        assertThat(a.simhash()).isNotEqualTo(b.simhash());
        assertThat(a.numberHashes()).doesNotContainAnyElementsOf(b.numberHashes());
    }

    @Test
    void differentMasterSecretsGiveDifferentFingerprints() {
        NormalizedText t = n.normalize(Q);
        QuestionFingerprint a = new FingerprintVault("master-secret-one-1234567", mh).fingerprint("X", t);
        QuestionFingerprint b = new FingerprintVault("master-secret-two-1234567", mh).fingerprint("X", t);
        assertThat(Arrays.equals(a.minhash(), b.minhash())).isFalse();
    }

    @Test
    void sameKeyIsDeterministic() {
        FingerprintVault v = new FingerprintVault("master-secret-abcdefghijkl", mh);
        QuestionFingerprint a = v.fingerprint("x-board", n.normalize(Q));
        QuestionFingerprint b = v.fingerprint("X-BOARD", n.normalize(Q));
        assertThat(a.minhash()).isEqualTo(b.minhash());
        assertThat(a.simhash()).isEqualTo(b.simhash());
    }

    @Test
    void fingerprintContainsNoPlaintext() {
        FingerprintVault v = new FingerprintVault("master-secret-abcdefghijkl", mh);
        QuestionFingerprint fp = v.fingerprint("X", n.normalize(Q));
        String dump = Arrays.toString(fp.minhash()) + fp.simhash() + fp.numberHashes() + fp;
        for (String word : new String[]{"convex", "lens", "focal", "image", "cnvks", "15 cm"}) {
            assertThat(dump.toLowerCase()).doesNotContain(word);
        }
        assertThat(fp.numberHashes()).doesNotContain(15L);
    }

    @Test
    void rejectsWeakMasterSecret() {
        assertThatThrownBy(() -> new FingerprintVault("short", mh)).isInstanceOf(IllegalArgumentException.class);
    }
}
