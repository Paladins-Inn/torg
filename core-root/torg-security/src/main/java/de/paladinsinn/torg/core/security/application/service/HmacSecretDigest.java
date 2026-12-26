/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.domain.SecretDigest;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A keyed digest (ADR-061, ADR-064): HMAC-SHA-256 with sub-keys derived from the keys of the field encryption
 * ({@code torg.encryption.keys.[<key id>]}, ADR-009). The digest never uses such a key directly: it derives a sub-key of
 * its own per key id and purpose, {@code HMAC-SHA-256(<key>, <context>)}, so the field encryption and the digests of
 * the different purposes never share a key (domain separation). The comparison runs in constant time; no log contains
 * a value, a digest, or a key.
 */
@Slf4j
public final class HmacSecretDigest implements SecretDigest {
    /** The context of the digests of the API keys. */
    public static final String API_KEY_CONTEXT = "torg-api-key-digest-v1";
    /** The context of the digests of the Discord ids. */
    public static final String DISCORD_ID_CONTEXT = "torg-discord-id-digest-v1";
    /** The context of the digests of the link codes. */
    public static final String LINK_CODE_CONTEXT = "torg-link-code-digest-v1";
    /** The MAC algorithm. */
    static final String ALGORITHM = "HmacSHA256";
    private static final Pattern CONTEXT = Pattern.compile("[a-z0-9-]{1,64}");

    private final Map<String, SecretKeySpec> subKeys;
    private final String currentKey;

    /**
     * @param keys       the keys of the field encryption by their id, each the Base64 text of the key bytes.
     * @param currentKey the id of the key that computes new digests; {@code null} or blank if none is configured.
     * @param context    the purpose of the digest, for example {@value #API_KEY_CONTEXT}.
     * @throws IllegalStateException    if a key is no Base64 text or empty, or the current key is not configured.
     * @throws IllegalArgumentException if the context is malformed.
     */
    // Explicit constructor: it derives the sub-keys and validates the current key.
    public HmacSecretDigest(final Map<String, String> keys, final String currentKey, final String context) {
        if (context == null || !CONTEXT.matcher(context).matches()) {
            throw new IllegalArgumentException("The context of a digest must have 1 to 64 lowercase letters, digits, "
                    + "or hyphens.");
        }
        Map<String, SecretKeySpec> derived = new LinkedHashMap<>();
        if (keys != null) {
            keys.forEach((id, value) -> derived.put(id, derive(id, value, context)));
        }
        this.subKeys = Map.copyOf(derived);
        this.currentKey = currentKey == null || currentKey.isBlank() ? null : currentKey.strip();
        if (this.currentKey != null && !subKeys.containsKey(this.currentKey)) {
            throw new IllegalStateException("The current key of the digest is not configured. key=" + this.currentKey);
        }
        if (this.currentKey == null) {
            log.warn("No key for the digest configured; no digest can be computed. context={}", context);
        }
    }

    @Override
    public Digest digest(final String value) {
        if (currentKey == null) {
            throw new IllegalStateException("No key for the digest configured.");
        }
        return new Digest(currentKey, hmac(subKeys.get(currentKey), value));
    }

    @Override
    public boolean matches(final String value, final String keyId, final String stored) {
        SecretKeySpec subKey = keyId == null ? null : subKeys.get(keyId);
        if (subKey == null) {
            log.warn("Digest refused: its key is not configured. keyId={}", keyId);
            return false;
        }
        return SecretDigest.equalInConstantTime(hmac(subKey, value), stored);
    }

    @Override
    public List<String> candidates(final String value) {
        List<String> result = new ArrayList<>();
        if (currentKey != null) {
            result.add(hmac(subKeys.get(currentKey), value));
        }
        subKeys.forEach((id, subKey) -> {
            if (!id.equals(currentKey)) {
                result.add(hmac(subKey, value));
            }
        });
        return List.copyOf(result);
    }

    private static SecretKeySpec derive(final String id, final String encoded, final String context) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encoded == null ? "" : encoded.strip());
        } catch (IllegalArgumentException malformed) {
            throw new IllegalStateException("The key of the digest is no Base64 text. key=" + id);
        }
        if (key.length == 0) {
            throw new IllegalStateException("The key of the digest is empty. key=" + id);
        }
        return new SecretKeySpec(mac(ALGORITHM, key, context.getBytes(StandardCharsets.UTF_8)), ALGORITHM);
    }

    private static String hmac(final SecretKeySpec subKey, final String text) {
        return HexFormat.of().formatHex(mac(ALGORITHM, subKey.getEncoded(), text.getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * @param algorithm the MAC algorithm.
     * @param key       the key bytes.
     * @param data      the data.
     * @return the MAC of the data.
     * @throws IllegalStateException if the runtime does not know the algorithm.
     */
    static byte[] mac(final String algorithm, final byte[] key, final byte[] data) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(key, algorithm));
            return mac.doFinal(data);
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("The MAC algorithm is not available: " + algorithm, failure);
        }
    }
}
