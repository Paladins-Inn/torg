/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

/**
 * The success level of an unplanned mission or of one operative in it, as the report records it. Unlike a debrief, a
 * report may record a failure.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public enum ReportSuccess {
    /** The mission failed. */
    FAILED,
    /** A success. */
    SUCCESS,
    /** A good success. */
    GOOD,
    /** An outstanding success. */
    OUTSTANDING
}
