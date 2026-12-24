/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluation;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluationQuery;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeOperative;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeRow;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointAssignmentPort;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointScope;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

/**
 * Use cases for the computed assignment and the evaluation of a decision point (ADR-062). The decision point decides
 * who may read anything: an unrated or deleted point looks like a missing one to the callers who may not see it, and
 * the lists of reports, rows, operatives, and notes to operatives are for {@code ORGA}, {@code JUDGE}, and
 * {@code ADMIN} only ({@link DecisionPointVisibility}).
 *
 * @author klenkes74
 * @since 2.1.1
 */
@Slf4j
@RequiredArgsConstructor
public class DecisionPointEvaluationService implements DecisionPointEvaluationQuery {
    @NonNull
    private final DecisionPointPersistencePort points;
    @NonNull
    private final DecisionPointAssignmentPort assignments;

    @Override
    public Page<Mission> missions(final UUID id, final PageRequest request, final OperativeCaller caller) {
        boolean publishedOnly = !DecisionPointVisibility.canSeeUnpublishedMissions(caller);
        Page<Mission> result = assignments.missions(scope(id, caller), publishedOnly, request);
        log.debug("Listed the missions of a decision point. decisionPoint={}, publishedOnly={}, total={}",
                id, publishedOnly, result.totalElements());
        return result;
    }

    @Override
    public Page<Report> reports(final UUID id, final PageRequest request, final OperativeCaller caller) {
        return assignments.reports(restrictedScope(id, caller), request);
    }

    @Override
    public Page<NoteToOperatives> notes(final UUID id, final PageRequest request, final OperativeCaller caller) {
        // The links to the notes to operatives are secret (ADR-062, D2).
        return assignments.notes(restrictedScope(id, caller), request);
    }

    @Override
    public DecisionPointEvaluation evaluation(final UUID id, final OperativeCaller caller) {
        DecisionPointEvaluation result = assignments.evaluation(scope(id, caller));
        log.debug("Evaluated decision point. decisionPoint={}, debriefs={}, withoutResult={}, reports={}",
                id, result.debriefTotal(), result.missionsWithoutResult(), result.reportTotal());
        return result;
    }

    @Override
    public Page<OutcomeRow> outcomes(final UUID id, final OutcomeFilter filter, final PageRequest request,
                                     final OperativeCaller caller) {
        return assignments.outcomes(restrictedScope(id, caller), filter, request);
    }

    @Override
    public Page<OutcomeOperative> operatives(final UUID id, final OutcomeFilter filter, final PageRequest request,
                                             final OperativeCaller caller) {
        return assignments.operatives(restrictedScope(id, caller), filter, request);
    }

    /** The scope of a decision point the caller may read; deleted points only for the callers who read all. */
    private DecisionPointScope scope(final UUID id, final OperativeCaller caller) {
        return points.findById(id)
                .filter(point -> DecisionPointVisibility.canRead(point, caller))
                .map(DecisionPointScope::of)
                .orElseThrow(() -> {
                    log.info("Decision point not found for the evaluation. decisionPoint={}, caller={}",
                            id, caller.logId());
                    return new DecisionPointNotFoundException(id);
                });
    }

    private DecisionPointScope restrictedScope(final UUID id, final OperativeCaller caller) {
        DecisionPointScope result = scope(id, caller);
        if (!DecisionPointVisibility.canSeeAssignments(caller)) {
            log.info("Assignments of a decision point denied. decisionPoint={}, caller={}", id, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        return result;
    }
}
