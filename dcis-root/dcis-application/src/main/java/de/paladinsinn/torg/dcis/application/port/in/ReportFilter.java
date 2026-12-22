/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Search criteria for reports (the faction is always given separately).
 *
 * @param commander      only reports of this commander (id of the user profile); {@code null} for any. Only the managers
 *                       and the commander themself may name a commander.
 * @param from           only reports at or after this time; {@code null} for no lower bound.
 * @param to             only reports before this time; {@code null} for no upper bound.
 * @param includeDeleted {@code true} to include deleted reports; only {@code ADMIN}, {@code JUDGE}, and {@code ORGA}
 *                       may ask for them (ADR-007, {@link DeletedEntries}).
 * @author klenkes74
 * @since 2.0.1
 */
public record ReportFilter(UUID commander, OffsetDateTime from, OffsetDateTime to, boolean includeDeleted) {
    /** @return a filter matching all active reports. */
    public static ReportFilter all() {
        return new ReportFilter(null, null, null, false);
    }

    /**
     * @param commander the id of the user profile of the commander.
     * @return a filter matching the active reports of the commander, for the page of the commander.
     */
    public static ReportFilter ofCommander(final UUID commander) {
        return new ReportFilter(commander, null, null, false);
    }
}
