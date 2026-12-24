/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

/**
 * What an arbitration is about (ADR-060).
 *
 * @author klenkes74
 * @since 2.2.0
 */
public enum ArbitrationSubjectType {
    /** A debrief; the commander of its briefing is challenged. */
    DEBRIEF,
    /** A report; its commander is challenged. */
    REPORT,
    /** The preceding judge of another arbitration. */
    JUDGE,
    /** An entry of the arbitration-blocklist of another arbitration. */
    BLOCKLIST_ENTRY
}
