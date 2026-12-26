/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * A keyed digest of a secret or an identifier (ADR-061, ADR-064): the only form in which the system stores API keys,
 * Discord link codes, and the lookup value of a Discord id. The implementation keeps the algorithm and the server keys
 * out of the domain. Server keys rotate: the current key computes new digests, and every configured key checks the
 * digests it computed.
 */
public interface SecretDigest {
    /**
     * @param value the value in plain text.
     * @return the digest of the value with the current server key.
     * @throws IllegalStateException if no server key is configured.
     */
    Digest digest(String value);

    /**
     * Compares the digest of a value with a stored digest in constant time.
     *
     * @param value  the value in plain text.
     * @param keyId  the stored id of the server key of the digest.
     * @param stored the stored digest; may be {@code null}.
     * @return {@code true} if the digest of the value with the named server key equals the stored digest.
     */
    boolean matches(String value, String keyId, String stored);

    /**
     * @param value the value in plain text.
     * @return the digests of the value with every configured server key, the current key first: the candidates of a
     *         lookup by digest; empty if no server key is configured.
     */
    List<String> candidates(String value);

    /**
     * @param computed the computed digest.
     * @param stored   the stored digest; may be {@code null}.
     * @return {@code true} if both are equal, compared in constant time.
     */
    static boolean equalInConstantTime(final String computed, final String stored) {
        if (stored == null) {
            return false;
        }
        return MessageDigest.isEqual(computed.getBytes(StandardCharsets.US_ASCII),
                stored.getBytes(StandardCharsets.US_ASCII));
    }

    /**
     * A digest.
     *
     * @param keyId the id of the server key that computed the digest.
     * @param value the digest as 64 lowercase hexadecimal digits.
     */
    record Digest(String keyId, String value) {
        @Override
        public String toString() {
            return "Digest[keyId=" + keyId + ", value=REDACTED]";
        }
    }
}
