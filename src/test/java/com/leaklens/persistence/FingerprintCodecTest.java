package com.leaklens.persistence;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Round-trips of the column encodings used by {@link FingerprintRepository}. */
class FingerprintCodecTest {

    @Test
    void minhashSignatureRoundTripsIncludingExtremes() {
        long[] sig = {0L, -1L, Long.MIN_VALUE, Long.MAX_VALUE, 42L, -987654321L};
        String encoded = FingerprintRepository.encode(sig);
        assertThat(encoded).matches("[A-Za-z0-9+/=]+");
        assertThat(FingerprintRepository.decode(encoded)).containsExactly(sig);
    }

    @Test
    void emptySignatureRoundTrips() {
        assertThat(FingerprintRepository.decode(FingerprintRepository.encode(new long[0]))).isEmpty();
    }

    @Test
    void numberHashSetRoundTripsIncludingNegativeHashes() {
        Set<Long> hashes = Set.of(1L, -1L, Long.MIN_VALUE, 0xCAFEBABEL);
        String encoded = FingerprintRepository.encodeSet(hashes);
        assertThat(FingerprintRepository.decodeSet(encoded)).isEqualTo(hashes);
    }

    @Test
    void numberHashEncodingIsOrderIndependent() {
        assertThat(FingerprintRepository.encodeSet(Set.of(3L, 1L, 2L)))
                .isEqualTo(FingerprintRepository.encodeSet(Set.of(2L, 3L, 1L)));
    }

    @Test
    void emptyOrNullNumberColumnDecodesToEmptySet() {
        assertThat(FingerprintRepository.encodeSet(Set.of())).isEmpty();
        assertThat(FingerprintRepository.decodeSet("")).isEmpty();
        assertThat(FingerprintRepository.decodeSet(null)).isEmpty();
    }
}
