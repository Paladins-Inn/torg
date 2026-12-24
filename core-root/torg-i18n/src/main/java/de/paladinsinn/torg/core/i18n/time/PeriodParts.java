/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import java.time.Period;

/**
 * A {@link Period} split into months, weeks, and days for a period picker. {@code Period} knows no weeks: a week is
 * stored as seven days, and years are shown as twelve months each.
 *
 * @param months the months, years included.
 * @param weeks  the whole weeks of the days.
 * @param days   the remaining days.
 */
public record PeriodParts(int months, int weeks, int days) {
    /** Days of a week. */
    public static final int DAYS_PER_WEEK = 7;

    /**
     * @param period the period; {@code null} means an empty period.
     * @return the parts: months from {@link Period#toTotalMonths()}, weeks = days / 7, and the remaining days.
     * @throws ArithmeticException if the months do not fit an {@code int}.
     */
    public static PeriodParts of(Period period) {
        if (period == null) {
            return new PeriodParts(0, 0, 0);
        }
        return new PeriodParts(Math.toIntExact(period.toTotalMonths()),
                period.getDays() / DAYS_PER_WEEK, period.getDays() % DAYS_PER_WEEK);
    }

    /**
     * @return the period of the months and of the weeks as seven days each plus the days.
     * @throws ArithmeticException if the days do not fit an {@code int}.
     */
    public Period toPeriod() {
        return Period.of(0, months, Math.addExact(Math.multiplyExact(weeks, DAYS_PER_WEEK), days));
    }
}
