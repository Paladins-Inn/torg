/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * Driving port: prepares the DCIS for the purge of a closed user profile (ADR-064). The purge of {@code torg-security}
 * calls it through its purge hook, in the transaction of the purge of that one profile, while the profile still
 * exists. Afterwards nothing of the DCIS refers to the profile or keeps its personal data (ADR-041, ADR-053).
 *
 * @author klenkes74
 * @since 4.1.0
 */
@FunctionalInterface
public interface ProfilePurgeCommand {
    /**
     * Pseudonymizes the operatives that the profile owns, rewrites the history entries that the profile wrote or that
     * belong to it, removes the profile from the briefings, reports, and arbitrations, and removes it as owner of the
     * uploaded images that stay (ADR-042); joins the transaction of the caller.
     *
     * @param profileId the id of the closed profile that the purge deletes next.
     * @return what the DCIS changed, as counts only.
     */
    PurgedProfile pseudonymizeForPurge(UUID profileId);

    /**
     * What the DCIS changed for the purge of one profile, as counts only, so the log names no personal data.
     *
     * @param operatives the pseudonymized operatives.
     * @param references the other references that the DCIS removed or rewrote.
     */
    record PurgedProfile(int operatives, ReleasedReferences references) {
    }

    /**
     * The references to a profile that the DCIS removed or rewrote before its purge.
     *
     * @param historyEntries the history entries that lost their creator or belong to the profile, rewritten with the
     *                       text of the pseudonymization (ADR-053).
     * @param commanders     the briefings and reports that lost their commander.
     * @param arbitrations   the references of arbitrations to the profile that became empty: judge, starter, and the
     *                       users of a challenged blocklist entry.
     * @param parties        the removed parties of arbitrations.
     * @param blocks         the removed entries of arbitration-blocklists and the entries that lost the profile as the
     *                       user who added them, and the same for the handler blocks of the briefings (ADR-056).
     */
    record ReleasedReferences(int historyEntries, int commanders, int arbitrations, int parties, int blocks) {
    }
}
