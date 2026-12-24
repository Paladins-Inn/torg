/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;

import java.util.UUID;

/**
 * Driving port: the assigned objects and the evaluation of a decision point (ADR-062). The assignment is computed
 * from the time window [earliest start, target time] and the factions of the decision point and is never stored.
 * Every method first resolves the decision point like {@link DecisionPointQuery#findById} with deleted entries for the
 * callers who may see them ({@link DecisionPointVisibility}).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public interface DecisionPointEvaluationQuery {
    /**
     * The assigned missions: not deleted, the end (start plus period) in the window, at least one faction of the point.
     * Unpublished missions only for {@code ORGA}, {@code JUDGE}, and {@code ADMIN}. The latest start first.
     *
     * @param id      the id of the decision point.
     * @param request the requested page.
     * @param caller  the reader.
     * @return a page of the assigned missions.
     * @throws DecisionPointNotFoundException if the caller may not see the decision point.
     */
    Page<Mission> missions(UUID id, PageRequest request, OperativeCaller caller);

    /**
     * The assigned reports: not deleted, the date in the window, the faction one of the point. The latest date first.
     *
     * @param id      the id of the decision point.
     * @param request the requested page.
     * @param caller  the reader; {@code ORGA}, {@code JUDGE}, or {@code ADMIN}.
     * @return a page of the assigned reports.
     * @throws DecisionPointNotFoundException if the caller may not see the decision point.
     * @throws OperativeAccessDeniedException if the caller may not see the assignments.
     */
    Page<Report> reports(UUID id, PageRequest request, OperativeCaller caller);

    /**
     * The assigned notes to operatives, a secret link: not deleted, the end (start plus period) in the window, at least
     * one faction of the point. The latest start first.
     *
     * @param id      the id of the decision point.
     * @param request the requested page.
     * @param caller  the reader; {@code ORGA}, {@code JUDGE}, or {@code ADMIN}.
     * @return a page of the assigned notes to operatives.
     * @throws DecisionPointNotFoundException if the caller may not see the decision point.
     * @throws OperativeAccessDeniedException if the caller may not see the assignments.
     */
    Page<NoteToOperatives> notes(UUID id, PageRequest request, OperativeCaller caller);

    /**
     * @param id     the id of the decision point.
     * @param caller the reader.
     * @return the evaluation numbers; the same for every reader.
     * @throws DecisionPointNotFoundException if the caller may not see the decision point.
     */
    DecisionPointEvaluation evaluation(UUID id, OperativeCaller caller);

    /**
     * The rows of the debriefs and reports of the evaluation, the latest date first.
     *
     * @param id      the id of the decision point.
     * @param filter  the filters.
     * @param request the requested page.
     * @param caller  the reader; {@code ORGA}, {@code JUDGE}, or {@code ADMIN}.
     * @return a page of the rows.
     * @throws DecisionPointNotFoundException if the caller may not see the decision point.
     * @throws OperativeAccessDeniedException if the caller may not see the assignments.
     */
    Page<OutcomeRow> outcomes(UUID id, OutcomeFilter filter, PageRequest request, OperativeCaller caller);

    /**
     * The operatives of the rows of {@link #outcomes}, the latest date first, then by name. Source and target select the
     * rows; the outcome filters the success level of the operative itself (decision F28).
     *
     * @param id      the id of the decision point.
     * @param filter  the filters; the outcome is the success level of the operative.
     * @param request the requested page.
     * @param caller  the reader; {@code ORGA}, {@code JUDGE}, or {@code ADMIN}.
     * @return a page of the operatives.
     * @throws DecisionPointNotFoundException if the caller may not see the decision point.
     * @throws OperativeAccessDeniedException if the caller may not see the assignments.
     */
    Page<OutcomeOperative> operatives(UUID id, OutcomeFilter filter, PageRequest request, OperativeCaller caller);
}
