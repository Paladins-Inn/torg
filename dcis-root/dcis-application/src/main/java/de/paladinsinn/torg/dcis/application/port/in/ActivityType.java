/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * The kind of an activity of an operative or a commander in the common list of briefings and reports.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public enum ActivityType {
    /** A briefing of a mission. */
    BRIEFING,
    /** A report of an unplanned mission. */
    REPORT
}
