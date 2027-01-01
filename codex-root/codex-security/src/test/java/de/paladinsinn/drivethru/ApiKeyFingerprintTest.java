/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ApiKeyFingerprint} normalization, SHA-256 hex derivation,
 * redacted diagnostic output, and constant-time equality.
 */
class ApiKeyFingerprintTest {

    private static final int SHA256_HEX_LENGTH = 64;
    private static final String SAMPLE_KEY = "aabbccddeeff00112233445566778899aabbccdd";
    private static final String OTHER_KEY = "1122334455667788990011223344556677889900";

    @Test
    void normalizesSurroundingWhitespaceAndProducesLowercaseSha256Hex() {
        ApiKeyFingerprint trimmed = ApiKeyFingerprint.of(SAMPLE_KEY);
        ApiKeyFingerprint padded = ApiKeyFingerprint.of("  \t" + SAMPLE_KEY + "\n ");

        assertThat(trimmed.value())
                .hasSize(SHA256_HEX_LENGTH)
                .matches("[0-9a-f]{64}")
                .doesNotContain(SAMPLE_KEY);
        assertThat(padded).isEqualTo(trimmed).hasSameHashCodeAs(trimmed);
        assertThat(padded.value()).isEqualTo(trimmed.value());
    }

    @Test
    void distinguishesDifferentKeysAndRedactsToString() {
        ApiKeyFingerprint first = ApiKeyFingerprint.of(SAMPLE_KEY);
        ApiKeyFingerprint second = ApiKeyFingerprint.of(OTHER_KEY);

        assertThat(first).isNotEqualTo(second).isNotEqualTo(SAMPLE_KEY).isNotEqualTo(null);
        assertThat(first.toString())
                .contains("REDACTED")
                .doesNotContain(SAMPLE_KEY)
                .doesNotContain(first.value());
    }

    @Test
    void rejectsMissingBlankOrMalformedValues() {
        assertThatThrownBy(() -> ApiKeyFingerprint.of(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ApiKeyFingerprint.of("   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ApiKeyFingerprint("not-a-sha256-digest"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ApiKeyFingerprint("A".repeat(SHA256_HEX_LENGTH)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
