/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

/**
 * The status of the registration of an operative for a briefing.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public enum ParticipationStatus {
    /** Registered, but not yet confirmed by the commander of the briefing. */
    TENTATIVE,
    /** Confirmed by the commander of the briefing: the operative takes part. */
    CONFIRMED,
    /** Declined by the commander of the briefing: the operative does not take part. */
    DECLINED
}
