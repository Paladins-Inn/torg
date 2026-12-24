/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.AwardDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointDetailDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointEvaluationDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointPageDto;
import de.paladinsinn.torg.dcis.api.dto.DecisionPointSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.FactionXpDto;
import de.paladinsinn.torg.dcis.api.dto.LevelCountDto;
import de.paladinsinn.torg.dcis.api.dto.OutcomeOperativeDto;
import de.paladinsinn.torg.dcis.api.dto.OutcomeOperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.OutcomeRowDto;
import de.paladinsinn.torg.dcis.api.dto.OutcomeRowPageDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluation;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeOperative;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeRow;
import de.paladinsinn.torg.dcis.domain.model.CampaignOutcome;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.support.DecisionPointImages;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Maps the decision points, their evaluation, and the XP accounts of the factions to the DTOs of the REST API
 * (ADR-014, ADR-062). Timestamps leave the API in UTC as {@link Instant}, factions as sorted slugs, and states,
 * outcomes, and sources as language neutral slugs. The state of a decision point follows from the clock, so the caller
 * hands it over as function.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR,
        imports = DecisionPointImages.class)
public interface DecisionPointApiMapper {
    /**
     * @param point       the decision point.
     * @param state       the state of a decision point now.
     * @param contextPath the context path of the request, prefixed to the image.
     * @return the list representation.
     */
    @Mapping(target = "imageUrl", expression = "java(DecisionPointImages.url(point.getImage(), contextPath))")
    @Mapping(target = "earliestStart", expression = "java(utc(point.getEarliestStart()))")
    @Mapping(target = "target", expression = "java(utc(point.getTarget()))")
    @Mapping(target = "factions", expression = "java(sorted(point.getFactions()))")
    @Mapping(target = "state", expression = "java(state.apply(point).getSlug())")
    @Mapping(target = "rated", expression = "java(utc(point.getRated()))")
    @Mapping(target = "deleted", expression = "java(point.isDeleted())")
    DecisionPointSummaryDto toSummary(DecisionPoint point, @Context Function<DecisionPoint, DecisionPointState> state,
                                      @Context String contextPath);

    /**
     * @param point       the decision point.
     * @param state       the state of a decision point now.
     * @param contextPath the context path of the request, prefixed to the image.
     * @return the detail representation.
     */
    @Mapping(target = "imageUrl", expression = "java(DecisionPointImages.url(point.getImage(), contextPath))")
    @Mapping(target = "earliestStart", expression = "java(utc(point.getEarliestStart()))")
    @Mapping(target = "target", expression = "java(utc(point.getTarget()))")
    @Mapping(target = "factions", expression = "java(sorted(point.getFactions()))")
    @Mapping(target = "state", expression = "java(state.apply(point).getSlug())")
    @Mapping(target = "rated", expression = "java(utc(point.getRated()))")
    @Mapping(target = "awards", expression = "java(awards(point.getAwards()))")
    @Mapping(target = "created", expression = "java(utc(point.getCreated()))")
    @Mapping(target = "modified", expression = "java(utc(point.getModified()))")
    @Mapping(target = "deleted", expression = "java(point.isDeleted())")
    @Mapping(target = "deletedAt", expression = "java(utc(point.getDeleted()))")
    DecisionPointDetailDto toDetail(DecisionPoint point, @Context Function<DecisionPoint, DecisionPointState> state,
                                    @Context String contextPath);

    /**
     * @param page        the page of decision points.
     * @param state       the state of a decision point now.
     * @param contextPath the context path of the request.
     * @return the page representation.
     */
    default DecisionPointPageDto toPage(final Page<DecisionPoint> page,
                                        final Function<DecisionPoint, DecisionPointState> state,
                                        final String contextPath) {
        return new DecisionPointPageDto(page.content().stream().map(point -> toSummary(point, state, contextPath))
                .toList(), page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    /**
     * @param evaluation the evaluation numbers.
     * @return their representation, every level with its count.
     */
    default DecisionPointEvaluationDto toEvaluation(final DecisionPointEvaluation evaluation) {
        List<LevelCountDto> debriefs = evaluation.debriefs().entrySet().stream()
                .map(entry -> new LevelCountDto(CampaignOutcome.of(entry.getKey()).getSlug(), entry.getValue()))
                .toList();
        List<LevelCountDto> reports = evaluation.reports().entrySet().stream()
                .map(entry -> new LevelCountDto(CampaignOutcome.of(entry.getKey()).getSlug(), entry.getValue()))
                .toList();
        return new DecisionPointEvaluationDto(debriefs, evaluation.debriefTotal(), evaluation.missionsWithoutResult(),
                evaluation.missionTotal(), reports, evaluation.reportTotal());
    }

    /**
     * @param row a row of the evaluation.
     * @return its representation.
     */
    default OutcomeRowDto toRow(final OutcomeRow row) {
        return new OutcomeRowDto(row.source().getSlug(), row.id(), row.target(), row.briefing(), row.name(),
                row.faction(), utc(row.date()), row.outcome().getSlug());
    }

    /**
     * @param page a page of rows.
     * @return its representation.
     */
    default OutcomeRowPageDto toRowPage(final Page<OutcomeRow> page) {
        return new OutcomeRowPageDto(page.content().stream().map(this::toRow).toList(), page.page(), page.size(),
                page.totalElements(), page.totalPages());
    }

    /**
     * @param page a page of operatives.
     * @return its representation.
     */
    default OutcomeOperativePageDto toOperativePage(final Page<OutcomeOperative> page) {
        return new OutcomeOperativePageDto(page.content().stream()
                .map(operative -> new OutcomeOperativeDto(operative.operative(), operative.name(), operative.faction(),
                        operative.success() == null ? null : operative.success().getSlug(), toRow(operative.row())))
                .toList(), page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    /**
     * @param account the XP account of a faction.
     * @return its representation.
     */
    default FactionXpDto toXp(final FactionXp account) {
        return new FactionXpDto(account.getSlug(), account.getBalance(), account.getVersion(),
                utc(account.getModified()));
    }

    /**
     * @param awards the awards of a rating.
     * @return their representations, sorted by faction.
     */
    default List<AwardDto> awards(final List<FactionAward> awards) {
        return awards.stream().sorted(Comparator.comparing(FactionAward::faction))
                .map(award -> new AwardDto(award.faction(), award.xp(), award.balanceAfter())).toList();
    }

    /**
     * @param value a timestamp, or {@code null}.
     * @return the instant of the timestamp (UTC), or {@code null}.
     */
    default Instant utc(final OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }

    /**
     * @param factions the slugs of the factions.
     * @return the slugs, sorted.
     */
    default List<String> sorted(final Set<String> factions) {
        return factions.stream().sorted().toList();
    }
}
