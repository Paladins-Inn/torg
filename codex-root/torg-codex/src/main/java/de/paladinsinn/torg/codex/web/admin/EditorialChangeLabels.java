/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.core.persistence.history.web.ChangeLabels;

import java.util.List;
import java.util.stream.Stream;

/**
 * The labels of the editor for the changed fields of a catalog entry (ADR-066): the ones of the field descriptors.
 *
 * @param fields the descriptors of the changed fields
 */
record EditorialChangeLabels(List<Field> fields) implements ChangeLabels {
    @Override
    public String field(final String path) {
        int dot = path.indexOf('.');
        String key = dot < 0 ? path : path.substring(0, dot);
        Stream<Field> named = fields.stream().filter(field -> field.key().equals(key));
        if (dot >= 0) {
            String child = path.substring(dot + 1);
            named = named.flatMap(field -> field.children().stream()).filter(field -> field.key().equals(child));
        }
        return named.map(Field::label).findFirst().orElse(path);
    }
}
