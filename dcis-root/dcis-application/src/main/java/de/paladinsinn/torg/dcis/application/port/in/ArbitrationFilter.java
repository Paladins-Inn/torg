/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * Search criteria for arbitrations (ADR-060). Arbitrations are global, so there is no faction.
 *
 * @param includeConcluded {@code true} to include arbitrations with a judgment.
 * @param includeDeleted   {@code true} to include deleted arbitrations; only {@code ADMIN}, {@code JUDGE}, and
 *                         {@code ORGA} may ask for them (ADR-007, {@link DeletedEntries}).
 * @author klenkes74
 * @since 2.2.0
 */
public record ArbitrationFilter(boolean includeConcluded, boolean includeDeleted) {
    /** @return a filter matching the active arbitrations: neither deleted nor concluded. */
    public static ArbitrationFilter active() {
        return new ArbitrationFilter(false, false);
    }
}
