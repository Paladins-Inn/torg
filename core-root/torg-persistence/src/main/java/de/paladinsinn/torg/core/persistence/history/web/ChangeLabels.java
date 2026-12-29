/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

import java.util.Optional;

/**
 * Turns the technical names and values of a change into texts of the application. The path of a field inside an embedded
 * value is {@code <field>.<inner field>}, for example {@code team.status}.
 */
public interface ChangeLabels {
    /**
     * @param path the path of the field.
     * @return its label.
     */
    String field(String path);

    /**
     * @param path  the path of the field.
     * @param value a single value, never {@code null}, a collection, or an embedded value.
     * @return a readable text, for example the name of an object; empty for the default text of the type.
     */
    default Optional<String> value(final String path, final Object value) {
        return Optional.empty();
    }
}
