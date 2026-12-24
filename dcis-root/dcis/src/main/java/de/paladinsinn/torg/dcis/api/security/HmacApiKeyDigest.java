/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.domain.model.ApiKeyDigest;
import de.paladinsinn.torg.dcis.domain.model.ApiKeySecret;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The keyed digest of the API keys (ADR-061): HMAC-SHA-256 of the whole key with a server key.
 *
 * <p>The server keys come from the mounted keys of the field encryption ({@code dcis.encryption.keys.<key id>},
 * ADR-009, ADR-027). The digest never uses such a key directly: it derives a sub-key of its own per key id,
 * {@code HMAC-SHA-256(<key>, "dcis-api-key-digest-v1")}, so the field encryption and the digest never share a key
 * (domain separation). A new key gets the digest with the current key ({@code dcis.encryption.current-key}) and stores
 * its key id. A stored digest is checked with the key of its stored key id, so the keys rotate and older keys stay
 * verifiable as long as their key stays configured.</p>
 *
 * <p>A digest without a key id is the plain SHA-256 hash of the first version; it is still accepted. A digest whose
 * key is not configured is refused. Without a current key, no key can be created (fail closed). The comparison runs in
 * constant time; no log contains a key, a digest, or a server key.</p>
 */
@Slf4j
public final class HmacApiKeyDigest implements ApiKeyDigest {
    /** The MAC algorithm of the sub-keys and the digests. */
    static final String ALGORITHM = "HmacSHA256";
    /** The context of the derivation of a sub-key from a key of the field encryption. */
    static final String CONTEXT = "dcis-api-key-digest-v1";

    private final Map<String, SecretKeySpec> subKeys;
    private final String currentKey;

    /**
     * @param keys       the keys of the field encryption by their id, each the Base64 text of the key bytes.
     * @param currentKey the id of the key that computes new digests; {@code null} or blank if none is configured.
     * @throws IllegalStateException if a key is no Base64 text or empty, or if the current key is not configured.
     */
    // Explicit constructor: it derives the sub-keys and validates the current key.
    public HmacApiKeyDigest(final Map<String, String> keys, final String currentKey) {
        Map<String, SecretKeySpec> derived = new LinkedHashMap<>();
        if (keys != null) {
            keys.forEach((id, value) -> derived.put(id, derive(id, value)));
        }
        this.subKeys = Map.copyOf(derived);
        this.currentKey = currentKey == null || currentKey.isBlank() ? null : currentKey.strip();
        if (this.currentKey != null && !subKeys.containsKey(this.currentKey)) {
            throw new IllegalStateException("The current key of the API key digest is not configured. key="
                    + this.currentKey);
        }
        if (this.currentKey == null) {
            log.warn("No key for the API key digest configured; API keys cannot be created.");
        } else {
            log.info("API key digest configured. currentKey={}, keys={}", this.currentKey, subKeys.size());
        }
    }

    @Override
    public Digest digest(final ApiKeySecret secret) {
        if (currentKey == null) {
            throw new IllegalStateException("No key for the API key digest configured.");
        }
        return new Digest(currentKey, hmac(subKeys.get(currentKey), secret.value()));
    }

    @Override
    public boolean matches(final ApiKeySecret secret, final String keyId, final String stored) {
        if (keyId == null) {
            // A plain SHA-256 hash of the first version.
            return ApiKeyDigest.sha256().matches(secret, null, stored);
        }
        SecretKeySpec subKey = subKeys.get(keyId);
        if (subKey == null) {
            log.warn("API key refused: the key of its digest is not configured. keyId={}", keyId);
            return false;
        }
        return ApiKeyDigest.equalInConstantTime(hmac(subKey, secret.value()), stored);
    }

    private static SecretKeySpec derive(final String id, final String encoded) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encoded == null ? "" : encoded.strip());
        } catch (IllegalArgumentException malformed) {
            throw new IllegalStateException("The key of the API key digest is no Base64 text. key=" + id);
        }
        if (key.length == 0) {
            throw new IllegalStateException("The key of the API key digest is empty. key=" + id);
        }
        return new SecretKeySpec(mac(ALGORITHM, key, CONTEXT.getBytes(StandardCharsets.UTF_8)), ALGORITHM);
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
            // Every Java runtime must support HmacSHA256 (javax.crypto.Mac).
            throw new IllegalStateException("The MAC algorithm is not available: " + algorithm, failure);
        }
    }
}
