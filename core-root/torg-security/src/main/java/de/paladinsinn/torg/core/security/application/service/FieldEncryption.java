/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import lombok.extern.slf4j.Slf4j;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Application-side encryption of sensitive database fields (ADR-009): AES-256 in GCM mode with a random 96-bit IV per
 * value and a 128-bit tag, so a changed or swapped value fails to decrypt.
 *
 * <p>The stored text is {@code v1:<key id>:<Base64 of IV and cipher text>}. The key id names the key that encrypted the
 * value, so keys can rotate: the current key encrypts new values, and every configured key decrypts the values that it
 * encrypted. Without keys the application starts, but every encryption and every decryption of a stored value fails,
 * so no sensitive value is ever stored in plain text. Keys and values never reach a log. The keys come from
 * {@code torg.encryption} (ADR-064).</p>
 */
@Slf4j
public class FieldEncryption {
    /** The prefix of the format version. */
    static final String VERSION = "v1";
    private static final int PARTS = 3;
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final Pattern KEY_ID = Pattern.compile("[A-Za-z0-9_-]{1,32}");
    private static final String UNKNOWN_FORMAT = "The stored value is not encrypted in a known format.";

    private final Map<String, SecretKey> keys;
    private final String currentKey;
    private final SecureRandom random;

    /**
     * @param keys       the keys by their id, each the Base64 text of 32 bytes; {@code null} for none.
     * @param currentKey the id of the key that encrypts new values; {@code null} or blank for none.
     * @param random     the source of the IVs.
     * @throws IllegalStateException if a key id or a key is malformed, or the current key is not configured.
     */
    // Explicit constructor: it parses and validates the keys and copies the key map defensively.
    public FieldEncryption(final Map<String, String> keys, final String currentKey, final SecureRandom random) {
        this.random = Objects.requireNonNull(random, "random");
        Map<String, SecretKey> parsed = new LinkedHashMap<>();
        (keys == null ? Map.<String, String>of() : keys).forEach((id, value) -> parsed.put(checkedId(id), key(id, value)));
        this.keys = Map.copyOf(parsed);
        this.currentKey = currentKey == null || currentKey.isBlank() ? null : currentKey.strip();
        if (this.currentKey != null && !this.keys.containsKey(this.currentKey)) {
            throw new IllegalStateException("The current field encryption key is not configured. key="
                    + this.currentKey);
        }
        if (this.currentKey == null) {
            log.warn("No field encryption key configured; sensitive fields can neither be stored nor read.");
        } else {
            log.info("Field encryption configured. currentKey={}, keys={}", this.currentKey, this.keys.size());
        }
    }

    private static String checkedId(final String id) {
        if (id == null || !KEY_ID.matcher(id).matches()) {
            throw new IllegalStateException("A field encryption key id must have 1 to 32 letters, digits, - or _.");
        }
        return id;
    }

    private static SecretKey key(final String id, final String value) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(value == null ? "" : value.strip());
        } catch (IllegalArgumentException malformed) {
            throw new IllegalStateException("The field encryption key is no Base64 text. key=" + id);
        }
        if (bytes.length != KEY_BYTES) {
            throw new IllegalStateException("A field encryption key must have 32 bytes. key=" + id);
        }
        return new SecretKeySpec(bytes, "AES");
    }

    /**
     * @param plain the value; {@code null} stays {@code null}.
     * @return the encrypted value with the current key.
     * @throws IllegalStateException if no key is configured.
     */
    public String encrypt(final String plain) {
        if (plain == null) {
            return null;
        }
        if (currentKey == null) {
            throw new IllegalStateException("No field encryption key configured.");
        }
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        byte[] cipherText = run(Cipher.ENCRYPT_MODE, keys.get(currentKey), iv, plain.getBytes(StandardCharsets.UTF_8));
        return VERSION + ":" + currentKey + ":" + Base64.getEncoder().encodeToString(
                ByteBuffer.allocate(iv.length + cipherText.length).put(iv).put(cipherText).array());
    }

    /**
     * @param stored the stored value; {@code null} stays {@code null}.
     * @return the plain value.
     * @throws IllegalStateException if the value is malformed, its key is not configured, or it was changed.
     */
    public String decrypt(final String stored) {
        if (stored == null) {
            return null;
        }
        String[] parts = stored.split(":", PARTS);
        if (parts.length != PARTS || !VERSION.equals(parts[0])) {
            throw new IllegalStateException(UNKNOWN_FORMAT);
        }
        SecretKey key = keys.get(parts[1]);
        if (key == null) {
            throw new IllegalStateException("The field encryption key of a stored value is not configured. key="
                    + parts[1]);
        }
        byte[] data;
        try {
            data = Base64.getDecoder().decode(parts[2]);
        } catch (IllegalArgumentException malformed) {
            throw new IllegalStateException(UNKNOWN_FORMAT);
        }
        if (data.length <= IV_BYTES) {
            throw new IllegalStateException(UNKNOWN_FORMAT);
        }
        byte[] iv = new byte[IV_BYTES];
        byte[] cipherText = new byte[data.length - IV_BYTES];
        ByteBuffer.wrap(data).get(iv).get(cipherText);
        return new String(run(Cipher.DECRYPT_MODE, key, iv, cipherText), StandardCharsets.UTF_8);
    }

    private static byte[] run(final int mode, final SecretKey key, final byte[] iv, final byte[] input) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(input);
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("A sensitive field could not be encrypted or decrypted.", failure);
        }
    }
}
