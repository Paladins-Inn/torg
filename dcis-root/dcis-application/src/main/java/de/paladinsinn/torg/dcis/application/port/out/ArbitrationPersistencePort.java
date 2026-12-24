/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Driven port: persistence of the arbitrations with their parties and their arbitration-blocklists (ADR-060).
 *
 * <p>An arbitration is active while it is neither deleted nor has a judgment. The read methods fill the display names
 * of the judge, of the parties, and of the user who started the arbitration from their user profiles; the names are
 * never stored with the arbitration.</p>
 *
 * @author klenkes74
 * @since 2.2.0
 */
public interface ArbitrationPersistencePort {
    /**
     * @param id the id of the arbitration.
     * @return the arbitration with its parties and blocklist, deleted and concluded ones included, if it exists.
     */
    Optional<Arbitration> findById(UUID id);

    /**
     * @param filter  the search criteria: concluded and deleted arbitrations only on request.
     * @param viewer  the user profile the result is restricted to: the arbitrations of which the profile is a party
     *                or which it started; {@code null} for no restriction.
     * @param request the requested page.
     * @return a page of the matching arbitrations, the newest first (creation time descending), then by id.
     */
    Page<Arbitration> search(ArbitrationFilter filter, UUID viewer, PageRequest request);

    /**
     * @param judge the id of the user profile of a judge.
     * @return the active arbitrations of which the judge is the preceding judge.
     */
    List<Arbitration> findActiveByJudge(UUID judge);

    /**
     * @param profiles the ids of user profiles.
     * @return the entries of the arbitration-blocklists of the active arbitrations that involve at least one of the
     *         profiles.
     */
    Set<ArbitrationBlock> findActiveBlocksOf(Collection<UUID> profiles);

    /**
     * The basis of the automatic assignment: the latest {@code judgeAssignedAt} of each judge over all arbitrations,
     * deleted and concluded ones included.
     *
     * @param judges the ids of the user profiles of the judges.
     * @return the time of the last assignment of each judge; a judge without an assignment is missing.
     */
    Map<UUID, OffsetDateTime> lastJudgeAssignments(Collection<UUID> judges);

    /**
     * Stores the arbitration with its parties and blocklist and its history entry in one transaction: both are
     * stored, or neither (ADR-053). The version is checked and raised (optimistic locking).
     *
     * @param arbitration the arbitration to create or update.
     * @param entry       the history entry of the change.
     * @return the persisted arbitration.
     */
    Arbitration save(Arbitration arbitration, HistoryEntry entry);
}
