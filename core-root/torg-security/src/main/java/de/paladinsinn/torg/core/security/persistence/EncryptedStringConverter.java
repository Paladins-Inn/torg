/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.application.service.FieldEncryption;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Encrypts a sensitive text column (ADR-009, ADR-064) with the {@link FieldEncryption} of torg-security: the column
 * holds {@code v1:<key id>:<Base64>}, never the plain value. Hibernate creates the converter through the Spring bean
 * container, which injects the encryption.
 */
@Converter
@RequiredArgsConstructor
public class EncryptedStringConverter implements AttributeConverter<String, String> {
    @NonNull
    private final FieldEncryption encryption;

    @Override
    public String convertToDatabaseColumn(final String attribute) {
        return encryption.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(final String column) {
        return encryption.decrypt(column);
    }
}
