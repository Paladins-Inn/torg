/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The form of the API keys of an application (ADR-061, ADR-064): the configured marker, for example {@code codex_}, an
 * identifier of eight lowercase hexadecimal digits, an underscore, and 43 characters of Base64url without padding,
 * which encode 32 random bytes (256 bit). The prefix {@code <marker><id>} is no secret.
 */
public final class ApiKeyFormat {
    /** The longest prefix (column {@code prefix}). */
    public static final int MAX_PREFIX_LENGTH = 32;
    private static final Pattern MARKER_PATTERN = Pattern.compile("[a-z][a-z0-9]{0,22}_");
    private static final int ID_BYTES = 4;
    private static final int SECRET_BYTES = 32;

    private final String marker;
    private final Pattern form;

    /**
     * @param marker the marker at the start of every key: a lowercase letter, up to 22 lowercase letters or digits,
     *               and an underscore.
     * @throws IllegalArgumentException if the marker is malformed.
     */
    public ApiKeyFormat(final String marker) {
        if (marker == null || !MARKER_PATTERN.matcher(marker).matches()) {
            throw new IllegalArgumentException("The API key marker must be a lowercase letter, up to 22 lowercase "
                    + "letters or digits, and an underscore: " + marker);
        }
        this.marker = marker;
        this.form = Pattern.compile(Pattern.quote(marker) + "[0-9a-f]{8}_[A-Za-z0-9_-]{43}");
    }

    /**
     * @return the marker.
     */
    public String marker() {
        return marker;
    }

    /**
     * @param random a cryptographically strong generator.
     * @return a new key.
     */
    public ApiKeySecret generate(final SecureRandom random) {
        byte[] id = new byte[ID_BYTES];
        byte[] secret = new byte[SECRET_BYTES];
        random.nextBytes(id);
        random.nextBytes(secret);
        return new ApiKeySecret(marker + HexFormat.of().formatHex(id) + "_"
                + Base64.getUrlEncoder().withoutPadding().encodeToString(secret), prefixLength());
    }

    /**
     * @param presented the text that a client sent; may be {@code null}.
     * @return the key; empty if the text is no key of this form. The text never reaches a message.
     */
    public Optional<ApiKeySecret> parse(final String presented) {
        if (presented == null || !form.matcher(presented).matches()) {
            return Optional.empty();
        }
        return Optional.of(new ApiKeySecret(presented, prefixLength()));
    }

    private int prefixLength() {
        return marker.length() + 2 * ID_BYTES;
    }
}
