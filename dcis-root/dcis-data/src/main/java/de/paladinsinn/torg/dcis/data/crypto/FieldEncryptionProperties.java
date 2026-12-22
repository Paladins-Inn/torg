/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.crypto;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The keys of the field encryption ({@code dcis.encryption}, ADR-009). The keys come from a mounted secret (ADR-027),
 * never from the code or the image: one property {@code dcis.encryption.keys.<key id>} per key, each the Base64 text of
 * 32 random bytes (AES-256), and {@code dcis.encryption.current-key}, the id of the key that encrypts new values. Older
 * keys stay configured as long as values encrypted with them exist (key rotation).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "dcis.encryption")
public class FieldEncryptionProperties {
    /** The id of the key that encrypts new values; empty if field encryption is not configured. */
    private String currentKey;
    /** The keys by their id, each the Base64 text of 32 bytes. */
    private Map<String, String> keys = new LinkedHashMap<>();
}
