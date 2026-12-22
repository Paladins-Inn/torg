/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import java.time.Period;

/**
 * Maps the ISO 8601 periods of missions and notes to operatives between the domain model and their text columns.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class PeriodMapping {
    /**
     * @param value the ISO 8601 text, for example {@code P3M}; may be {@code null}.
     * @return the period; {@code null} for {@code null}.
     */
    public static Period toPeriod(final String value) {
        return value == null ? null : Period.parse(value);
    }

    /**
     * @param period the period; may be {@code null}.
     * @return the ISO 8601 text; {@code null} for {@code null}.
     */
    public static String toText(final Period period) {
        return period == null ? null : period.toString();
    }
}
