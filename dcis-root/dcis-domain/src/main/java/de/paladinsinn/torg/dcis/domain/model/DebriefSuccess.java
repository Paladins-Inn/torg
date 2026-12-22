/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

/**
 * The success level of a mission or of one operative in a mission, as the debrief records it. A debrief always
 * records a success: a mission without success has no debrief.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public enum DebriefSuccess {
    /** The mission met its success criteria. */
    SUCCESS,
    /** The mission met its good success criteria. */
    GOOD,
    /** The mission met its outstanding success criteria. */
    OUTSTANDING
}
