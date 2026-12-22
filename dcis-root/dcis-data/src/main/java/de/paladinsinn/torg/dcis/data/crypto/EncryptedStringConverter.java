/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Objects;

/**
 * Encrypts a sensitive text column (ADR-009) with {@link FieldEncryption}. Hibernate creates the converter through the
 * Spring bean container, which injects the encryption.
 */
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {
    private final FieldEncryption encryption;

    /**
     * @param encryption the field encryption.
     */
    public EncryptedStringConverter(final FieldEncryption encryption) {
        this.encryption = Objects.requireNonNull(encryption, "encryption");
    }

    @Override
    public String convertToDatabaseColumn(final String attribute) {
        return encryption.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(final String column) {
        return encryption.decrypt(column);
    }
}
