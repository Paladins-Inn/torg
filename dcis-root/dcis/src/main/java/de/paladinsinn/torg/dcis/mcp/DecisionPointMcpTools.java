/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointDetailDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointEvaluationDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointPageDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointRatingDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointWriteDto;
import de.paladinsinn.torg.dcis.api.dto.MissionPageDto;
import de.paladinsinn.torg.dcis.api.dto.OutcomeOperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.OutcomeRowPageDto;
import de.paladinsinn.torg.dcis.api.mapper.DecisionPointApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.MissionApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointCommand;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluationQuery;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeSource;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.DecisionPointImages;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

/**
 * The MCP tools of the decision points of the campaign (ADR-062, ADR-070), like the REST API at {@code /api/history}:
 * rated decision points are public with their missions and evaluation; the outcomes need {@code ORGA}, {@code JUDGE},
 * or {@code ADMIN}; {@code ORGA} and {@code ADMIN} create, change, rate, delete, and restore decision points.
 */
@Component
@RequiredArgsConstructor
public class DecisionPointMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.decision-points.enabled}. */
    public static final String GROUP = "decision-points";

    private final DecisionPointQuery query;
    private final DecisionPointCommand command;
    private final DecisionPointEvaluationQuery evaluation;
    private final DecisionPointApiMapper mapper;
    private final MissionApiMapper missions;
    private final DecisionPointImages images;
    private final DcisMcpSupport support;

    /**
     * @param faction        the faction of the decision points; {@code null} for all.
     * @param text           text searched in the name.
     * @param state          the state: planned, open, closed, or rated.
     * @param includeDeleted whether deleted decision points are listed.
     * @param page           the zero-based page.
     * @param size           the page size.
     * @return a page of decision points that the caller may see.
     */
    @McpTool(name = "decision_points_search", description = "Searches the decision points of the campaign that the "
            + "caller may see; anonymous callers see the rated ones.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    @SuppressWarnings("java:S107") // a search takes its filter parameters
    public DecisionPointPageDto decisionPointsSearch(
            @McpToolParam(description = "The faction slug.", required = false) final String faction,
            @McpToolParam(description = "Text searched in the name.", required = false) final String text,
            @McpToolParam(description = "The state slug.", required = false) final String state,
            @McpToolParam(description = "Whether deleted decision points are listed.", required = false)
            final Boolean includeDeleted,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        DecisionPointFilter filter = new DecisionPointFilter(DcisMcpSupport.text(text),
                faction == null ? null : support.getFactions().require(faction),
                state == null ? null : DecisionPointState.fromSlug(state), DcisMcpSupport.flag(includeDeleted));
        return mapper.toPage(query.search(filter, DcisMcpSupport.page(page, size), support.caller()), query::state,
                support.getContextPath());
    }

    /**
     * @param id             the id of the decision point.
     * @param includeDeleted whether a deleted decision point is shown.
     * @return the decision point.
     */
    @McpTool(name = "decision_point_get", description = "Shows a decision point.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public DecisionPointDetailDto decisionPointGet(
            @McpToolParam(description = "The id of the decision point.") final UUID id,
            @McpToolParam(description = "Whether a deleted decision point is shown.", required = false)
            final Boolean includeDeleted) {
        return detail(require(id, DcisMcpSupport.flag(includeDeleted), support.caller()));
    }

    /**
     * @param id the id of the decision point.
     * @return the numbers of the evaluation.
     */
    @McpTool(name = "decision_point_evaluation", description = "Shows the evaluation numbers of a decision point.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public DecisionPointEvaluationDto decisionPointEvaluation(
            @McpToolParam(description = "The id of the decision point.") final UUID id) {
        return mapper.toEvaluation(evaluation.evaluation(id, support.caller()));
    }

    /**
     * @param id   the id of the decision point.
     * @param page the zero-based page.
     * @param size the page size.
     * @return the missions of the decision point that the caller may see.
     */
    @McpTool(name = "decision_point_missions", description = "Lists the missions of a decision point.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public MissionPageDto decisionPointMissions(
            @McpToolParam(description = "The id of the decision point.") final UUID id,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return missions.toPage(evaluation.missions(id, DcisMcpSupport.page(page, size), support.caller()),
                support.getContextPath());
    }

    /**
     * @param id      the id of the decision point.
     * @param outcome the outcome level slug.
     * @param source  the source slug.
     * @param target  the id of a target.
     * @param page    the zero-based page.
     * @param size    the page size.
     * @return the rows of the outcomes.
     */
    @McpTool(name = "decision_point_outcomes", description = "Lists the outcome rows of a decision point.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, roles = {"ORGA", "JUDGE", "ADMIN"}, group = GROUP)
    @SuppressWarnings("java:S107") // a list takes its filter parameters
    public OutcomeRowPageDto decisionPointOutcomes(
            @McpToolParam(description = "The id of the decision point.") final UUID id,
            @McpToolParam(description = "The outcome level slug.", required = false) final String outcome,
            @McpToolParam(description = "The source slug.", required = false) final String source,
            @McpToolParam(description = "The id of a target.", required = false) final UUID target,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return mapper.toRowPage(evaluation.outcomes(id, filter(outcome, source, target),
                DcisMcpSupport.page(page, size), support.caller()));
    }

    /**
     * @param id      the id of the decision point.
     * @param outcome the outcome level slug.
     * @param source  the source slug.
     * @param target  the id of a target.
     * @param page    the zero-based page.
     * @param size    the page size.
     * @return the operatives of the outcomes.
     */
    @McpTool(name = "decision_point_operatives", description = "Lists the operatives of the outcomes of a decision "
            + "point.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, roles = {"ORGA", "JUDGE", "ADMIN"}, group = GROUP)
    @SuppressWarnings("java:S107") // a list takes its filter parameters
    public OutcomeOperativePageDto decisionPointOperatives(
            @McpToolParam(description = "The id of the decision point.") final UUID id,
            @McpToolParam(description = "The outcome level slug.", required = false) final String outcome,
            @McpToolParam(description = "The source slug.", required = false) final String source,
            @McpToolParam(description = "The id of a target.", required = false) final UUID target,
            @McpToolParam(description = "The zero-based page.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return mapper.toOperativePage(evaluation.operatives(id, filter(outcome, source, target),
                DcisMcpSupport.page(page, size), support.caller()));
    }

    /**
     * @param point the fields of the new decision point.
     * @return the created decision point.
     */
    @McpTool(name = "decision_point_create", description = "Creates a decision point.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public DecisionPointDetailDto decisionPointCreate(
            @McpToolParam(description = "The fields of the new decision point.") final DecisionPointWriteDto point) {
        DecisionPoint draft = apply(point, query.newDecisionPoint(null)).toBuilder().version(null).build();
        return detail(command.create(draft, point.historyEntry(), support.caller()));
    }

    /**
     * @param id    the id of the decision point.
     * @param point the new fields.
     * @return the changed decision point.
     */
    @McpTool(name = "decision_point_update", description = "Changes a decision point.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public DecisionPointDetailDto decisionPointUpdate(
            @McpToolParam(description = "The id of the decision point.") final UUID id,
            @McpToolParam(description = "The new fields.") final DecisionPointWriteDto point) {
        OperativeCaller caller = support.caller();
        DecisionPoint stored = require(id, false, caller);
        return detail(command.update(id, apply(point, stored), null, point.historyEntry(), caller));
    }

    /**
     * @param id     the id of the decision point.
     * @param rating the XP per faction, the XP shown before, and the long text shown before.
     * @return the rated decision point.
     */
    @McpTool(name = "decision_point_rate", description = "Rates a closed decision point with the XP per faction.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public DecisionPointDetailDto decisionPointRate(
            @McpToolParam(description = "The id of the decision point.") final UUID id,
            @McpToolParam(description = "The rating.") final DecisionPointRatingDto rating) {
        return detail(command.rate(id, rating.xp(), rating.expectedXp(), rating.expectedLongText(),
                rating.historyEntry(), support.caller()));
    }

    /**
     * @param id      the id of the decision point.
     * @param confirm the id of the decision point again.
     * @return the id of the deleted decision point.
     */
    @McpTool(name = "decision_point_delete", description = "Deletes a decision point; decision_point_restore brings "
            + "it back. Needs confirm with the exact id.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, confirm = "id", group = GROUP)
    public String decisionPointDelete(
            @McpToolParam(description = "The id of the decision point.") final UUID id,
            @McpToolParam(description = "The exact id, to confirm the deletion.", required = false)
            final String confirm) {
        command.delete(id, support.caller());
        return id.toString();
    }

    /**
     * @param id the id of the decision point.
     * @return the restored decision point.
     */
    @McpTool(name = "decision_point_restore", description = "Restores a deleted decision point.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, roles = {"ORGA", "ADMIN"}, write = true, group = GROUP)
    public DecisionPointDetailDto decisionPointRestore(
            @McpToolParam(description = "The id of the decision point.") final UUID id) {
        return detail(command.restore(id, support.caller()));
    }

    /** The fields of the REST API applied to a decision point, as {@code DecisionPointApiController} does. */
    private DecisionPoint apply(final DecisionPointWriteDto body, final DecisionPoint base) {
        List<Violation> violations = new ArrayList<>();
        DecisionPoint.DecisionPointBuilder builder = base.toBuilder()
                .name(body.name())
                .shortDescription(body.shortDescription())
                .longText(body.longText())
                .ced(body.ced())
                .image(images.choose(body.image(), violations).orElse(null));
        if (!violations.isEmpty()) {
            throw new InvalidDecisionPointException(violations);
        }
        if (body.earliestStart() != null) {
            builder.earliestStart(body.earliestStart().withOffsetSameInstant(ZoneOffset.UTC));
        }
        if (body.target() != null) {
            builder.target(body.target().withOffsetSameInstant(ZoneOffset.UTC));
        }
        if (body.factions() != null) {
            builder.clearFactions().factions(new LinkedHashSet<>(body.factions()));
        }
        return builder.build();
    }

    private static OutcomeFilter filter(final String outcome, final String source, final UUID target) {
        return new OutcomeFilter(outcome == null ? null : OutcomeLevel.fromSlug(outcome),
                source == null ? null : OutcomeSource.fromSlug(source), target);
    }

    private DecisionPointDetailDto detail(final DecisionPoint point) {
        return mapper.toDetail(point, query::state, support.getContextPath());
    }

    private DecisionPoint require(final UUID id, final boolean includeDeleted, final OperativeCaller caller) {
        return query.findById(id, includeDeleted, caller).orElseThrow(() -> new DecisionPointNotFoundException(id));
    }
}
