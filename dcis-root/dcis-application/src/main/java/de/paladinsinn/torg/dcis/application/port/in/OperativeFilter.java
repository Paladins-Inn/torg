/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;

/**
 * Search criteria for operatives (the faction is always given separately).
 *
 * @param text           the text the name contains (case-insensitive); {@code null} or blank for any.
 * @param cosm           the cosm slug; {@code null} or blank for any.
 * @param clearance      the clearance level; {@code null} for any.
 * @param includeRetired {@code true} to include retired operatives.
 */
public record OperativeFilter(String text, String cosm, ClearanceLevel clearance, boolean includeRetired) {
    /** @return a filter matching all active operatives. */
    public static OperativeFilter all() {
        return new OperativeFilter(null, null, null, false);
    }
}
