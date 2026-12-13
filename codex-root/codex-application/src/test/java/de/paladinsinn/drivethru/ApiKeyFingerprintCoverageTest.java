/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import org.junit.jupiter.api.Test;

import java.security.NoSuchAlgorithmException;
import java.security.Provider;
import java.security.Security;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Complements {@link ApiKeyFingerprintTest} with null validation, identity equality, and the
 * failure mode on a JVM without a SHA-256 {@link java.security.MessageDigest} provider.
 */
class ApiKeyFingerprintCoverageTest {

    private static final String SAMPLE_KEY = "aabbccddeeff00112233445566778899aabbccdd";

    @Test
    void rejectsNullDigests() {
        assertThatThrownBy(() -> new ApiKeyFingerprint(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void isEqualToItself() {
        ApiKeyFingerprint fingerprint = ApiKeyFingerprint.of(SAMPLE_KEY);

        assertThat(fingerprint.equals(fingerprint)).isTrue();
    }

    @Test
    void reportsAMissingSha256ProviderAsIllegalState() {
        ApiKeyFingerprint expected = ApiKeyFingerprint.of(SAMPLE_KEY);
        List<Provider> installed = Arrays.asList(Security.getProviders());
        Provider[] sha256Providers = Security.getProviders("MessageDigest.SHA-256");
        assertThat(sha256Providers).isNotEmpty();
        try {
            for (Provider provider : sha256Providers) {
                Security.removeProvider(provider.getName());
            }

            assertThatThrownBy(() -> ApiKeyFingerprint.of(SAMPLE_KEY))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("JDK does not support SHA-256")
                    .hasCauseInstanceOf(NoSuchAlgorithmException.class);
        } finally {
            for (Provider provider : sha256Providers) {
                Security.insertProviderAt(provider, installed.indexOf(provider) + 1);
            }
        }
        assertThat(Security.getProviders()).containsExactlyElementsOf(installed);
        assertThat(ApiKeyFingerprint.of(SAMPLE_KEY)).isEqualTo(expected);
    }
}
