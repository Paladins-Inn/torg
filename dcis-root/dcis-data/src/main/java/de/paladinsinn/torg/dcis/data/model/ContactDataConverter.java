/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import de.paladinsinn.torg.dcis.application.port.out.FieldCipherPort;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Encrypts a column with contact data (ADR-009) with the field encryption of {@code torg-security}: the column holds
 * {@code v1:<key id>:<Base64>}, never the plain value. Hibernate creates the converter through the Spring bean
 * container, which injects the port.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Converter
@RequiredArgsConstructor
public class ContactDataConverter implements AttributeConverter<String, String> {
    @NonNull
    private final FieldCipherPort cipher;

    @Override
    public String convertToDatabaseColumn(final String attribute) {
        return cipher.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(final String column) {
        return cipher.decrypt(column);
    }
}
