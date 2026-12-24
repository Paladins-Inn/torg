/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluation;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeOperative;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeRow;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;

/**
 * Driven port: the computed assignment of missions, reports, notes to operatives, and debriefs to a decision point,
 * and its evaluation (ADR-062). Deleted objects never count; a debrief counts only if neither it nor its briefing is
 * deleted and its briefing belongs to a faction of the scope. Ends and dates are compared in UTC, both limits of the
 * window included.
 *
 * @author klenkes74
 * @since 2.1.1
 */
public interface DecisionPointAssignmentPort {
    /**
     * @param scope         the scope of the decision point.
     * @param publishedOnly {@code true} to return published missions only.
     * @param request       the requested page.
     * @return the missions whose end (start plus period) lies in the window and that have a faction of the scope, the
     *         latest start first, then by name and id.
     */
    Page<Mission> missions(DecisionPointScope scope, boolean publishedOnly, PageRequest request);

    /**
     * @param scope   the scope of the decision point.
     * @param request the requested page.
     * @return the reports whose date lies in the window and whose faction is one of the scope, the latest date first,
     *         then by name and id.
     */
    Page<Report> reports(DecisionPointScope scope, PageRequest request);

    /**
     * @param scope   the scope of the decision point.
     * @param request the requested page.
     * @return the notes to operatives whose end (start plus period) lies in the window and that have a faction of the
     *         scope, the latest start first, then by name and id.
     */
    Page<NoteToOperatives> notes(DecisionPointScope scope, PageRequest request);

    /**
     * @param scope the scope of the decision point.
     * @return the numbers of the debriefs and reports per success level and of the missions without a debrief.
     */
    DecisionPointEvaluation evaluation(DecisionPointScope scope);

    /**
     * @param scope   the scope of the decision point.
     * @param filter  the filters.
     * @param request the requested page.
     * @return the rows of the debriefs and reports, the latest date first, then by source and id.
     */
    Page<OutcomeRow> outcomes(DecisionPointScope scope, OutcomeFilter filter, PageRequest request);

    /**
     * @param scope   the scope of the decision point.
     * @param filter  the filters: source and target select the rows, the outcome the success level of the operative
     *                (decision F28).
     * @param request the requested page.
     * @return the operatives of the rows, the latest date of the row first, then by the name of the operative.
     */
    Page<OutcomeOperative> operatives(DecisionPointScope scope, OutcomeFilter filter, PageRequest request);
}
