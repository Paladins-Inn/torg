/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Verifies the Ed25519 signature Discord attaches to every interaction request (SE06).
 *
 * <p>Discord signs {@code timestamp + body} with the private key of the application and sends the signature in
 * {@code X-Signature-Ed25519} and the timestamp (Unix seconds) in {@code X-Signature-Timestamp}. Requests with a
 * missing, malformed or wrong signature, or with a timestamp older than the configured maximum age, are rejected.</p>
 */
public final class Ed25519SignatureVerifier {

    /** DER prefix of an X.509 SubjectPublicKeyInfo for a raw 32 byte Ed25519 key. */
    private static final byte[] X509_ED25519_PREFIX = HexFormat.of().parseHex("302a300506032b6570032100");
    private static final int RAW_KEY_LENGTH = 32;

    private final PublicKey publicKey;
    private final Duration maxTimestampAge;
    private final Clock clock;

    /**
     * @param publicKeyHex    hex-encoded raw Ed25519 public key of the Discord application
     * @param maxTimestampAge maximum accepted age of the signed timestamp
     * @param clock           clock used for the timestamp check
     */
    // Explicit constructor: the public key is decoded from its hex form, which Lombok cannot express.
    public Ed25519SignatureVerifier(final String publicKeyHex, final Duration maxTimestampAge, final Clock clock) {
        this.publicKey = decodePublicKey(publicKeyHex);
        this.maxTimestampAge = maxTimestampAge;
        this.clock = clock;
    }

    /**
     * Checks signature and timestamp of an interaction request.
     *
     * @param signatureHex value of {@code X-Signature-Ed25519}
     * @param timestamp    value of {@code X-Signature-Timestamp}
     * @param body         raw request body
     * @return {@code true} if the request is authentic and fresh
     */
    public boolean verify(final String signatureHex, final String timestamp, final byte[] body) {
        if (signatureHex == null || timestamp == null || body == null || !isFresh(timestamp)) {
            return false;
        }
        try {
            byte[] signatureBytes = HexFormat.of().parseHex(signatureHex);
            return securityCall(() -> {
                Signature signature = Signature.getInstance("Ed25519");
                signature.initVerify(publicKey);
                signature.update(timestamp.getBytes(StandardCharsets.UTF_8));
                signature.update(body);
                return signature.verify(signatureBytes);
            }, "Discord signature could not be verified");
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    private boolean isFresh(final String timestamp) {
        try {
            Instant signedAt = Instant.ofEpochSecond(Long.parseLong(timestamp.strip()));
            Instant now = clock.instant();
            return !signedAt.isBefore(now.minus(maxTimestampAge)) && !signedAt.isAfter(now.plus(maxTimestampAge));
        } catch (NumberFormatException invalid) {
            return false;
        }
    }

    private static PublicKey decodePublicKey(final String publicKeyHex) {
        byte[] raw = HexFormat.of().parseHex(publicKeyHex == null ? "" : publicKeyHex.strip());
        if (raw.length != RAW_KEY_LENGTH) {
            throw new IllegalArgumentException("Discord public key must have 32 bytes");
        }
        byte[] encoded = new byte[X509_ED25519_PREFIX.length + RAW_KEY_LENGTH];
        System.arraycopy(X509_ED25519_PREFIX, 0, encoded, 0, X509_ED25519_PREFIX.length);
        System.arraycopy(raw, 0, encoded, X509_ED25519_PREFIX.length, RAW_KEY_LENGTH);
        return securityCall(() -> KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(encoded)),
                "Discord public key is not a valid Ed25519 key");
    }

    /**
     * Runs a JCA call and turns its checked failure into an {@link IllegalArgumentException}.
     *
     * @param call    JCA call
     * @param failure message of the exception
     * @param <T>     result type
     * @return the result of the call
     */
    static <T> T securityCall(final SecurityCall<T> call, final String failure) {
        try {
            return call.call();
        } catch (GeneralSecurityException cause) {
            throw new IllegalArgumentException(failure, cause);
        }
    }

    /**
     * JCA call that may fail with a checked security exception.
     *
     * @param <T> the result type of the call
     */
    @FunctionalInterface
    interface SecurityCall<T> {
        T call() throws GeneralSecurityException;
    }
}
