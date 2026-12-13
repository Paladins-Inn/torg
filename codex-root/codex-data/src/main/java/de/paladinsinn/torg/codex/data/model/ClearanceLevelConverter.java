/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
/**
 * JPA converter that persists a {@link ClearanceLevel} as its one-character
 * Greek symbol (e.g. "α") in the database column.
 * {@code autoApply = true} applies this converter to all ClearanceLevel fields automatically.
 */
@Converter(autoApply = true)
public class ClearanceLevelConverter implements AttributeConverter<ClearanceLevel, String> {
    @Override
    public String convertToDatabaseColumn(ClearanceLevel attribute) {
        return attribute == null ? null : attribute.getSymbol();
    }
    @Override
    public ClearanceLevel convertToEntityAttribute(String dbData) {
        return ClearanceLevel.fromDb(dbData);
    }
}
