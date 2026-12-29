/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.persistence.history.web.ChangeLabels;

import java.time.Period;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * The labels of the changed fields of the DCIS data objects and readable texts for their values (ADR-044, ADR-066): the names
 * of the objects behind the ids, of the factions and cosms, and of the levels, roles, and states.
 *
 * @param t        the localizer.
 * @param time     the formats of the reader.
 * @param factions the display names of the factions.
 * @param names    the names of the objects by their id, as far as the reader sees them.
 */
record HistoryChangeLabels(MessageLocalizer t, UserTime time, UnaryOperator<String> factions, Map<UUID, String> names)
        implements ChangeLabels {
    /** An embedded field has the label of its own name: {@code team.status} is {@code status}. */
    private static String name(final String path) {
        return path.substring(path.lastIndexOf('.') + 1);
    }

    @Override
    public String field(final String path) {
        return t.text("field." + name(path));
    }

    @Override
    public Optional<String> value(final String path, final Object value) {
        if (value instanceof UUID id) {
            return Optional.ofNullable(names.get(id));
        }
        if (!(value instanceof String text)) {
            return Optional.empty();
        }
        String slug = text.toLowerCase(Locale.ROOT).replace('_', '-');
        return switch (name(path)) {
            case "faction", "factions" -> Optional.of(factions.apply(text));
            case "cosm" -> Optional.of(t.label("cosm", text));
            case "period" -> Optional.of(time.period(Period.parse(text)));
            case "success" -> Optional.of(t.text("success." + slug));
            case "status" -> Optional.of(t.text("participation." + slug));
            case "side" -> Optional.of(t.text("campaign.side." + slug));
            case "role" -> Optional.of(t.text("arbitration.role." + slug));
            case "subjectType" -> Optional.of(t.text("arbitration.subject." + slug));
            default -> Optional.empty();
        };
    }
}
