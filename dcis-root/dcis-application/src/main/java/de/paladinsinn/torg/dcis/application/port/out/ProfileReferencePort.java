/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand.ReleasedReferences;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Driven port: removes the references of the DCIS data objects to a user profile before its purge (ADR-064), so that no
 * foreign key keeps the purge from deleting the profile and no data object keeps it. The operatives are no part of it:
 * the use case pseudonymizes them first (ADR-041).
 *
 * @author klenkes74
 * @since 4.1.0
 */
@FunctionalInterface
public interface ProfileReferencePort {
    /**
     * In the transaction of the caller:
     * <ul>
     *     <li>every history entry that the profile wrote, and every entry of the profile itself, loses its creator and
     *     gets the given text and time (ADR-053);</li>
     *     <li>every briefing and report of the profile loses its commander;</li>
     *     <li>every arbitration loses the profile as judge, starter, or user of the challenged blocklist entry;</li>
     *     <li>the profile is removed as party of arbitrations, every arbitration-blocklist entry of the profile is
     *     removed, and the entries that the profile added lose it;</li>
     *     <li>every handler block of a briefing of the profile is removed, and the blocks that the profile made lose it
     *     (ADR-056).</li>
     * </ul>
     *
     * @param profileId the id of the profile.
     * @param data      the text of the rewritten history entries.
     * @param modified  the time of the change.
     * @return the counts of the changed rows.
     */
    ReleasedReferences release(UUID profileId, String data, OffsetDateTime modified);
}
