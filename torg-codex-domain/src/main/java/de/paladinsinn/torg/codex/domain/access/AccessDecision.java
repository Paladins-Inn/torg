/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

/**
 * The outcome of the product-ownership access rule for one catalog entry (ADR-019).
 */
public enum AccessDecision {
    /** The entry has no product assignment; it is hidden from every caller (fail-closed). */
    UNASSIGNED,
    /** The caller owns at least one of the entry's products. */
    GRANTED,
    /** The entry exists but the caller owns none of its products; only a purchase teaser is shown. */
    TEASER
}
