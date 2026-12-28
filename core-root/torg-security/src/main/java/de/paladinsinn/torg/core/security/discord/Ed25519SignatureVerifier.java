/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Verifies the Ed25519 signature that Discord attaches to every interaction request (ADR-038).
 *
 * <p>Discord signs {@code timestamp + body} with the private key of the application and sends the signature in
 * {@code X-Signature-Ed25519} and the timestamp (Unix seconds) in {@code X-Signature-Timestamp}. A request with a
 * missing, malformed, or wrong signature, or with a timestamp outside the maximum age, is rejected.</p>
 */
public class Ed25519SignatureVerifier {
    /** DER prefix of an X.509 SubjectPublicKeyInfo for a raw 32 byte Ed25519 key. */
    private static final byte[] X509_ED25519_PREFIX = HexFormat.of().parseHex("302a300506032b6570032100");
    private static final int RAW_KEY_LENGTH = 32;

    private final PublicKey publicKey;
    private final Duration maxTimestampAge;
    private final Clock clock;

    /**
     * @param publicKeyHex    the hex-encoded raw Ed25519 public key of the Discord application.
     * @param maxTimestampAge the maximum accepted age of the signed timestamp.
     * @param clock           the clock of the timestamp check.
     * @throws IllegalArgumentException if the key is not a hex-encoded Ed25519 key of 32 bytes.
     */
    // Explicit constructor: the public key is decoded from its hex form, which Lombok cannot express.
    public Ed25519SignatureVerifier(final String publicKeyHex, final Duration maxTimestampAge, final Clock clock) {
        this(publicKeyHex, maxTimestampAge, clock, () -> KeyFactory.getInstance("Ed25519"));
    }

    /**
     * @param publicKeyHex    the hex-encoded raw Ed25519 public key of the Discord application.
     * @param maxTimestampAge the maximum accepted age of the signed timestamp.
     * @param clock           the clock of the timestamp check.
     * @param keyFactory      the factory of the key factory; a test replaces it with one that fails.
     * @throws IllegalArgumentException if the key is not a hex-encoded Ed25519 key of 32 bytes.
     */
    Ed25519SignatureVerifier(final String publicKeyHex, final Duration maxTimestampAge, final Clock clock,
                             final KeyFactories keyFactory) {
        this.publicKey = decodePublicKey(publicKeyHex, keyFactory);
        this.maxTimestampAge = maxTimestampAge;
        this.clock = clock;
    }

    /**
     * Checks the signature and the timestamp of an interaction request.
     *
     * @param signatureHex the value of {@code X-Signature-Ed25519}.
     * @param timestamp    the value of {@code X-Signature-Timestamp}.
     * @param body         the raw request body.
     * @return {@code true} if the request is authentic and fresh.
     */
    public boolean verify(final String signatureHex, final String timestamp, final byte[] body) {
        if (signatureHex == null || timestamp == null || body == null || !isFresh(timestamp)) {
            return false;
        }
        try {
            Signature signature = Signature.getInstance("Ed25519");
            signature.initVerify(publicKey);
            signature.update(timestamp.getBytes(StandardCharsets.UTF_8));
            signature.update(body);
            return signature.verify(HexFormat.of().parseHex(signatureHex));
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            // A signature of the wrong length or with a non-hex character is no valid signature.
            return false;
        }
    }

    private boolean isFresh(final String timestamp) {
        try {
            Instant signedAt = Instant.ofEpochSecond(Long.parseLong(timestamp.strip()));
            Instant now = clock.instant();
            return !signedAt.isBefore(now.minus(maxTimestampAge)) && !signedAt.isAfter(now.plus(maxTimestampAge));
        } catch (NumberFormatException | DateTimeException invalid) {
            // No number, or a number of seconds beyond every date: the header is not signed yet, so anybody can send it.
            return false;
        }
    }

    private static PublicKey decodePublicKey(final String publicKeyHex, final KeyFactories keyFactory) {
        byte[] raw = HexFormat.of().parseHex(publicKeyHex == null ? "" : publicKeyHex.strip());
        if (raw.length != RAW_KEY_LENGTH) {
            throw new IllegalArgumentException("The Discord public key must have 32 bytes.");
        }
        byte[] encoded = new byte[X509_ED25519_PREFIX.length + RAW_KEY_LENGTH];
        System.arraycopy(X509_ED25519_PREFIX, 0, encoded, 0, X509_ED25519_PREFIX.length);
        System.arraycopy(raw, 0, encoded, X509_ED25519_PREFIX.length, RAW_KEY_LENGTH);
        try {
            return keyFactory.get().generatePublic(new X509EncodedKeySpec(encoded));
        } catch (GeneralSecurityException invalid) {
            throw new IllegalArgumentException("The Discord public key is not a valid Ed25519 key.", invalid);
        }
    }

    /** Provides the key factory for Ed25519 keys. */
    @FunctionalInterface
    interface KeyFactories {
        /**
         * @return the key factory.
         * @throws GeneralSecurityException if the JDK has no key factory for Ed25519.
         */
        KeyFactory get() throws GeneralSecurityException;
    }
}
