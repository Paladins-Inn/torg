/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.api;

/** The effort of the model for one answer (ADR-071); a higher effort costs more tokens and time. */
public enum AiEffort {
    LOW,
    MEDIUM,
    HIGH,
    XHIGH,
    MAX
}
