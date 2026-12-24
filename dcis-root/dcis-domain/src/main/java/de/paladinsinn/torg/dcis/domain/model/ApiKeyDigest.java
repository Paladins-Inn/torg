/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * The digest of an API key (ADR-061): the only form of a key that the DCIS stores, 64 lowercase hexadecimal digits,
 * together with the id of the server key that computed it.
 *
 * <p>The strategy keeps the algorithm out of the key and its storage. The DCIS uses a keyed digest (HMAC-SHA-256 with
 * a key derived from the key of the field encryption, ADR-009): a copy of the table alone does not allow to check a
 * guessed key. The stored key id names the server key of a digest, so the server keys can rotate and older digests stay
 * verifiable. A digest without a key id is the plain SHA-256 hash of the first version ({@link #sha256()}).</p>
 *
 * @author klenkes74
 * @since 2.1.1
 */
public interface ApiKeyDigest {
    /** The plain SHA-256 hash of the whole key ({@link ApiKeySecret#hash()}), stored without a key id. */
    ApiKeyDigest SHA_256 = new ApiKeyDigest() {
        @Override
        public Digest digest(final ApiKeySecret secret) {
            return new Digest(null, secret.hash());
        }

        @Override
        public boolean matches(final ApiKeySecret secret, final String keyId, final String stored) {
            return keyId == null && equalInConstantTime(secret.hash(), stored);
        }
    };

    /**
     * @return the plain SHA-256 hash of the whole key, without a server key.
     */
    static ApiKeyDigest sha256() {
        return SHA_256;
    }

    /**
     * @param secret the key in plain text.
     * @return the digest of the key with the current server key.
     * @throws IllegalStateException if the strategy has no server key to compute a digest with.
     */
    Digest digest(ApiKeySecret secret);

    /**
     * Compares the digest of a key with a stored digest in constant time, so the time of the comparison reveals nothing
     * about the stored digest.
     *
     * @param secret the key that a client sent.
     * @param keyId  the stored id of the server key of the digest; {@code null} for a plain SHA-256 hash.
     * @param stored the stored digest; may be {@code null}.
     * @return {@code true} if the digest of the key with the named server key equals the stored digest.
     */
    boolean matches(ApiKeySecret secret, String keyId, String stored);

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
     * A digest of a key.
     *
     * @param keyId the id of the server key that computed the digest; {@code null} for a plain SHA-256 hash.
     * @param value the digest as 64 lowercase hexadecimal digits.
     */
    record Digest(String keyId, String value) {
        @Override
        public String toString() {
            // The digest never reaches a log.
            return "Digest[keyId=" + keyId + ", value=REDACTED]";
        }
    }
}
