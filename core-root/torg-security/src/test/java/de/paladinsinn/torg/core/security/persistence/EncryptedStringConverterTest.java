/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.application.service.FieldEncryption;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The converter of the encrypted columns (ADR-009), adapted from the DCIS crypto tests: it stores the cipher text of
 * the current key, reads it back, keeps {@code null}, and refuses without a key, so no value is ever stored in plain
 * text. The key is a fixed, synthetic test key.
 */
class EncryptedStringConverterTest {
    private static final String KEY = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";

    private final EncryptedStringConverter converter = new EncryptedStringConverter(
            new FieldEncryption(Map.of("test", KEY), "test", new SecureRandom()));

    @Test
    void aValueRoundTripsAsCipherText() {
        String column = converter.convertToDatabaseColumn("owner@example.invalid");

        assertThat(column).startsWith("v1:test:").doesNotContain("owner@example.invalid");
        assertThat(converter.convertToDatabaseColumn("owner@example.invalid")).as("a random IV per value")
                .isNotEqualTo(column);
        assertThat(converter.convertToEntityAttribute(column)).isEqualTo("owner@example.invalid");
    }

    @Test
    void nullStaysNull() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    @Test
    void withoutAKeyNothingIsStoredOrRead() {
        EncryptedStringConverter withoutKey = new EncryptedStringConverter(
                new FieldEncryption(Map.of(), null, new SecureRandom()));

        assertThatThrownBy(() -> withoutKey.convertToDatabaseColumn("syn")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> withoutKey.convertToEntityAttribute(converter.convertToDatabaseColumn("syn")))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> converter.convertToEntityAttribute("plain text"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theEncryptionIsRequired() {
        assertThatThrownBy(() -> new EncryptedStringConverter(null)).isInstanceOf(NullPointerException.class);
    }
}
