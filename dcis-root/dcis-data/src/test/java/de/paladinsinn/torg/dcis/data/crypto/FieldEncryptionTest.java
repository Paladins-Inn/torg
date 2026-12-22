/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.crypto;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The encryption of sensitive fields (ADR-009) with fixed, synthetic test keys: AES-GCM, key rotation by key id, and
 * failing closed without keys or with changed values.
 */
class FieldEncryptionTest {
    private static final String KEY_ONE = key(1);
    private static final String KEY_TWO = key(2);

    private static String key(final int seed) {
        byte[] bytes = new byte[32];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (seed * 31 + i);
        }
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static FieldEncryption encryption(final String current, final Map<String, String> keys) {
        FieldEncryptionProperties properties = new FieldEncryptionProperties();
        properties.setCurrentKey(current);
        properties.setKeys(keys);
        return new FieldEncryption(properties, new SecureRandom());
    }

    @Test
    void aValueRoundTripsAndTheStoredTextHidesIt() {
        FieldEncryption encryption = encryption("k1", Map.of("k1", KEY_ONE));

        String stored = encryption.encrypt("syn@example.invalid");

        assertThat(stored).startsWith("v1:k1:").doesNotContain("syn@example.invalid");
        assertThat(encryption.decrypt(stored)).isEqualTo("syn@example.invalid");
        assertThat(encryption.encrypt("syn@example.invalid")).as("a fresh IV per value").isNotEqualTo(stored);
        assertThat(encryption.encrypt(null)).isNull();
        assertThat(encryption.decrypt(null)).isNull();
    }

    @Test
    void anOlderKeyStillDecryptsAfterTheRotation() {
        String stored = encryption("k1", Map.of("k1", KEY_ONE)).encrypt("syn-value");
        FieldEncryption rotated = encryption(" k2 ", Map.of("k1", KEY_ONE, "k2", " " + KEY_TWO + " "));

        assertThat(rotated.decrypt(stored)).isEqualTo("syn-value");
        assertThat(rotated.encrypt("syn-value")).startsWith("v1:k2:");
    }

    @Test
    void withoutKeysNothingIsStoredOrRead() {
        FieldEncryption none = encryption(null, Map.of());
        FieldEncryption blank = encryption(" ", Map.of("k1", KEY_ONE));
        String stored = encryption("k1", Map.of("k1", KEY_ONE)).encrypt("syn-value");

        assertThatIllegalStateException().isThrownBy(() -> none.encrypt("syn-value"));
        assertThatIllegalStateException().isThrownBy(() -> blank.encrypt("syn-value"));
        assertThatIllegalStateException().isThrownBy(() -> none.decrypt(stored))
                .withMessageNotContaining("syn-value");
        assertThat(blank.decrypt(stored)).as("configured keys still read their values").isEqualTo("syn-value");
    }

    @Test
    void changedOrMalformedValuesFail() {
        FieldEncryption encryption = encryption("k1", Map.of("k1", KEY_ONE));
        String stored = encryption.encrypt("syn-value");
        String[] parts = stored.split(":");
        byte[] data = Base64.getDecoder().decode(parts[2]);
        data[data.length - 1] ^= 1;
        String tampered = "v1:k1:" + Base64.getEncoder().encodeToString(data);

        for (String value : new String[] {tampered, "syn-value", "v2:k1:" + parts[2], "v1:k1",
                "v1:k1:%%%", "v1:k1:" + Base64.getEncoder().encodeToString(new byte[12])}) {
            assertThatIllegalStateException().isThrownBy(() -> encryption.decrypt(value));
        }
        assertThatIllegalStateException().isThrownBy(() -> encryption.decrypt("v1:unknown:" + parts[2]))
                .withMessageContaining("unknown");
    }

    @Test
    void malformedKeysStopTheStart() {
        assertThatIllegalStateException().isThrownBy(() -> encryption("k1", Map.of("k1", "not base64!")));
        assertThatIllegalStateException().isThrownBy(() -> encryption("k1",
                Map.of("k1", Base64.getEncoder().encodeToString(new byte[16]))));
        assertThatIllegalStateException().isThrownBy(() -> encryption("k1", Map.of("bad id", KEY_ONE)));
        assertThatIllegalStateException().isThrownBy(() -> encryption("k3", Map.of("k1", KEY_ONE)))
                .withMessageContaining("k3");
        assertThatNullPointerException().isThrownBy(() ->
                new FieldEncryption(new FieldEncryptionProperties(), null));
    }

    @Test
    void theConverterEncryptsTheColumn() {
        EncryptedStringConverter converter = new EncryptedStringConverter(encryption("k1", Map.of("k1", KEY_ONE)));

        String column = converter.convertToDatabaseColumn("syn@example.invalid");
        assertThat(column).startsWith("v1:k1:");
        assertThat(converter.convertToEntityAttribute(column)).isEqualTo("syn@example.invalid");
        assertThatNullPointerException().isThrownBy(() -> new EncryptedStringConverter(null));
    }
}
