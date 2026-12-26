/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The keys of the field encryption and of the keyed digests ({@code torg.encryption}, ADR-009, ADR-061). The keys come
 * from a mounted secret (ADR-027, chart option {@code encryption}), never from the code or the image: one property
 * {@code torg.encryption.keys.[<key id>]} per key, each the Base64 text of 32 random bytes (AES-256), and
 * {@code torg.encryption.current-key}, the id of the key that encrypts new values. Older keys stay configured as long
 * as values encrypted with them exist (key rotation).
 */
@Getter
@Setter
@ConfigurationProperties(TorgEncryptionProperties.PREFIX)
public class TorgEncryptionProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "torg.encryption";

    /** The id of the key that encrypts new values; empty if field encryption is not configured. */
    private String currentKey;

    /** The keys by their id, each the Base64 text of 32 bytes. */
    private Map<String, String> keys = new LinkedHashMap<>();
}
