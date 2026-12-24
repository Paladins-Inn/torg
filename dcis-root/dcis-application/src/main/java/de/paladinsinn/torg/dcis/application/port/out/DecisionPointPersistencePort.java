/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the decision points of the campaign (ADR-062).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public interface DecisionPointPersistencePort {
    /**
     * @param id the id of the decision point.
     * @return the decision point with its rating, deleted ones included, if it exists.
     */
    Optional<DecisionPoint> findById(UUID id);

    /**
     * @param filter    the search criteria; the state {@code open} or {@code due} is decided with {@code now}.
     * @param ratedOnly {@code true} to return rated decision points only.
     * @param now       the current time, the limit between {@code open} and {@code due}.
     * @param request   the requested page.
     * @return a page of the matching decision points, the latest target time first, then by name and id.
     */
    Page<DecisionPoint> search(DecisionPointFilter filter, boolean ratedOnly, OffsetDateTime now,
                               PageRequest request);

    /**
     * Stores the decision point with its factions and its rating, and its history entry in one transaction: both are
     * stored, or neither (ADR-053).
     *
     * @param point the decision point to create or update; a version that differs from the stored one is refused.
     * @param entry the history entry of the change.
     * @return the persisted decision point.
     * @throws de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException if the stored decision point
     *                                                                                 has another version.
     */
    DecisionPoint save(DecisionPoint point, HistoryEntry entry);
}
