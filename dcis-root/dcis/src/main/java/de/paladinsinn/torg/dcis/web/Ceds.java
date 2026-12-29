/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.web.model.FormErrors;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.List;

/**
 * The Core Earth Date (CED) in the pages (ADR-062): a day of the game world, so no time zone ever moves it. The fragment
 * {@code dcis/fragments/ced.jte} shows it.
 *
 * @author klenkes74
 * @since 4.4.0
 */
final class Ceds {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private Ceds() {
    }

    /**
     * @param time the formats of the reader.
     * @param ced  the CED, or {@code null}.
     * @return the day in the language of the reader, or {@code null}.
     */
    static String label(final UserTime time, final LocalDate ced) {
        // The start of the day in the zone of the reader: the format converts into the same zone, so the day stays.
        return ced == null ? null : time.date(ced.atStartOfDay(time.zone()).toOffsetDateTime());
    }

    /**
     * @param ced the CED, or {@code null}.
     * @return the value of a date field, or {@code null}.
     */
    static String field(final LocalDate ced) {
        return ced == null ? null : ced.toString();
    }

    /**
     * @param value  the value of the date field.
     * @param errors the errors of the form; a value that is no day adds one.
     * @param t      the localizer.
     * @return the day; {@code null} for a blank value (the use case takes the preset or keeps the stored CED) and for an
     *         error.
     */
    static LocalDate parse(final String value, final FormErrors errors, final MessageLocalizer t) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.strip());
        } catch (DateTimeException noDay) {
            errors.addAll(List.of(Violation.of("ced", Violation.REQUIRED)), t);
            return null;
        }
    }
}
