/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

/** The part of a time or period input that an error belongs to; the application maps it to its form field. */
public enum TimeInputPart {
    /** The date field ({@code type="date"}). */
    DATE,
    /** The hour select (00 to 23). */
    HOUR,
    /** The minute select (00, 05, ... 55). */
    MINUTE,
    /** The time zone select. */
    ZONE,
    /** The months of a period. */
    MONTHS,
    /** The weeks of a period. */
    WEEKS,
    /** The days of a period. */
    DAYS,
    /** The period as a whole. */
    PERIOD
}
