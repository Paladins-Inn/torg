/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * Search criteria for debriefs (the faction is always given separately).
 *
 * @param mission        only debriefs of briefings of this mission; {@code null} for any.
 * @param includeDeleted {@code true} to include deleted debriefs; only {@code ADMIN}, {@code JUDGE}, and {@code ORGA}
 *                       may ask for them (ADR-007, {@link DeletedEntries}).
 * @author klenkes74
 * @since 2.0.1
 */
public record DebriefFilter(UUID mission, boolean includeDeleted) {
    /** @return a filter matching all active debriefs. */
    public static DebriefFilter all() {
        return new DebriefFilter(null, false);
    }
}
