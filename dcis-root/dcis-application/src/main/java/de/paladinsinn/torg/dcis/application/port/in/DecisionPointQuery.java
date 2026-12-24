/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;

import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reading decision points of the campaign (ADR-062). {@code ORGA}, {@code JUDGE}, and {@code ADMIN}
 * read every decision point; every other caller reads rated decision points that are not deleted only
 * ({@link DecisionPointVisibility}). Deleted decision points follow ADR-007 ({@link DeletedEntries}).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public interface DecisionPointQuery {
    /**
     * @param id             the id of the decision point.
     * @param includeDeleted whether a deleted decision point is returned too.
     * @param caller         the reader.
     * @return the decision point; empty if it does not exist, is deleted, or the caller may not see it.
     * @throws OperativeAccessDeniedException if the request asks for deleted entries and the caller may not see them.
     */
    Optional<DecisionPoint> findById(UUID id, boolean includeDeleted, OperativeCaller caller);

    /**
     * Pages the decision points that the caller may see, the latest target time first, then by name and id.
     *
     * @param filter  the search criteria.
     * @param request the requested page.
     * @param caller  the reader.
     * @return a page of the decision points.
     * @throws UnknownFactionException        if the filter names a faction that is not known.
     * @throws OperativeAccessDeniedException if the request asks for deleted entries and the caller may not see them.
     */
    Page<DecisionPoint> search(DecisionPointFilter filter, PageRequest request, OperativeCaller caller);

    /**
     * The rated decision points of a faction that are not deleted, the latest target time first: the tiles of the
     * home page. Public.
     *
     * @param faction the faction slug.
     * @param request the requested page.
     * @return a page of the rated decision points of the faction.
     * @throws UnknownFactionException if the faction is not known.
     */
    Page<DecisionPoint> ratedOfFaction(String faction, PageRequest request);

    /**
     * @param point the decision point.
     * @return its state now: {@code open}, {@code due}, or {@code rated}.
     */
    DecisionPointState state(DecisionPoint point);

    /**
     * Prepares a new, not yet persisted decision point (e.g. for an input form): spanning the faction, with the
     * earliest start now and the target time {@link #DEFAULT_WINDOW_MONTHS} months later.
     *
     * @param faction the faction slug; {@code null} for none.
     * @return the draft of the decision point.
     */
    DecisionPoint newDecisionPoint(String faction);

    /** The length of the time window of a new decision point, in months. */
    int DEFAULT_WINDOW_MONTHS = 3;
}
