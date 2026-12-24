/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The secret of an API key in plain text (ADR-061). The DCIS shows it once, right after the creation, and stores only
 * its hash ({@link #hash()}) and its prefix ({@link #prefix()}).
 *
 * <p>The text has the form {@code dcis_<id>_<secret>}: the fixed marker {@code dcis_}, an identifier of eight
 * lowercase hexadecimal digits, an underscore, and 43 characters of Base64url without padding, which encode 32 random
 * bytes (256 bit). The prefix {@code dcis_<id>} is no secret: the DCIS shows it in the list of the keys and finds the
 * key by it. The 256 bit of the secret part are independent of the prefix.</p>
 *
 * <p>{@link #toString()} never shows the secret, so a log or an exception message cannot reveal it.</p>
 *
 * @param value the whole key in plain text.
 * @author klenkes74
 * @since 2.1.1
 */
public record ApiKeySecret(String value) {
    /** The marker at the start of every key. */
    public static final String MARKER = "dcis_";
    /** The length of the prefix {@code dcis_<id>}. */
    public static final int PREFIX_LENGTH = 13;
    /** The length of the whole key. */
    public static final int LENGTH = 57;
    /** The number of random bytes of the identifier. */
    private static final int ID_BYTES = 4;
    /** The number of random bytes of the secret part: 256 bit. */
    private static final int SECRET_BYTES = 32;
    /** The form of a key. */
    private static final Pattern FORM = Pattern.compile("dcis_[0-9a-f]{8}_[A-Za-z0-9_-]{43}");
    /** The text of {@link #toString()}. */
    private static final String REDACTED = "ApiKeySecret[REDACTED]";

    /**
     * Validates the key.
     *
     * @param value the whole key in plain text.
     * @throws IllegalArgumentException if the value is no key of the DCIS.
     */
    public ApiKeySecret {
        Objects.requireNonNull(value, "value");
        if (!FORM.matcher(value).matches()) {
            // The message never repeats the value: it may be a secret of another system.
            throw new IllegalArgumentException("The value is no API key of the DCIS.");
        }
    }

    /**
     * @param random the source of the random bytes; a cryptographically strong generator.
     * @return a new key.
     */
    public static ApiKeySecret generate(final SecureRandom random) {
        byte[] id = new byte[ID_BYTES];
        byte[] secret = new byte[SECRET_BYTES];
        random.nextBytes(id);
        random.nextBytes(secret);
        return new ApiKeySecret(MARKER + HexFormat.of().formatHex(id) + "_"
                + Base64.getUrlEncoder().withoutPadding().encodeToString(secret));
    }

    /**
     * @param presented the text that a client sent; may be {@code null}.
     * @return the key; empty if the text is no key of the DCIS.
     */
    public static Optional<ApiKeySecret> parse(final String presented) {
        if (presented == null || !FORM.matcher(presented).matches()) {
            return Optional.empty();
        }
        return Optional.of(new ApiKeySecret(presented));
    }

    /**
     * @return the prefix {@code dcis_<id>}: no secret; it identifies the key in lists and lookups.
     */
    public String prefix() {
        return value.substring(0, PREFIX_LENGTH);
    }

    /**
     * @return the SHA-256 hash of the whole key as 64 lowercase hexadecimal digits; the only form the DCIS stores.
     */
    public String hash() {
        return hashOf(value);
    }

    /**
     * Compares the hash of this key with a stored hash in constant time, so the time of the comparison reveals nothing
     * about the stored hash.
     *
     * @param storedHash the stored hash; may be {@code null}.
     * @return {@code true} if the hash of this key equals the stored hash.
     */
    public boolean matches(final String storedHash) {
        if (storedHash == null) {
            return false;
        }
        return MessageDigest.isEqual(hash().getBytes(StandardCharsets.US_ASCII),
                storedHash.getBytes(StandardCharsets.US_ASCII));
    }

    @Override
    public String toString() {
        return REDACTED;
    }

    /**
     * @param text the text to hash.
     * @return the SHA-256 hash as 64 lowercase hexadecimal digits.
     */
    static String hashOf(final String text) {
        return hashOf(text, "SHA-256");
    }

    /**
     * @param text      the text to hash.
     * @param algorithm the name of the digest algorithm.
     * @return the hash as lowercase hexadecimal digits.
     * @throws IllegalStateException if the runtime does not know the algorithm.
     */
    static String hashOf(final String text, final String algorithm) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm)
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException missing) {
            // Every Java runtime must support SHA-256 (java.security.MessageDigest).
            throw new IllegalStateException("The digest algorithm is not available: " + algorithm, missing);
        }
    }
}
