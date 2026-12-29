/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

/**
 * The change of one field (ADR-066). The values are types of the JDK only: a value of an enum is its name, an embedded value
 * is a {@link java.util.Map} from its fields to their values, and a collection is a {@link java.util.List}. An empty value
 * is {@code null}.
 *
 * @param field    the name of the field in the entity.
 * @param oldValue the value before; {@code null} if the field was empty, for a new object, and if the value is not known
 *                 ({@link ObjectChange#previousKnown()}).
 * @param newValue the value after; {@code null} if the field is empty now or the object was removed.
 */
public record FieldChange(String field, Object oldValue, Object newValue) {
}
