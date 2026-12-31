/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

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
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointCommand;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluation;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluationQuery;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeOperative;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeRow;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeSource;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.DecisionPointImages;
import de.paladinsinn.torg.dcis.support.Factions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The decision point tools call the ports of the REST API with the caller of the request and apply the fields like
 * the REST API.
 */
class DecisionPointMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-000000000051");
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"), UUID.randomUUID());
    private static final OffsetDateTime START = OffsetDateTime.parse("2027-02-01T19:00:00+01:00");

    private final DecisionPointQuery query = mock(DecisionPointQuery.class);
    private final DecisionPointCommand command = mock(DecisionPointCommand.class);
    private final DecisionPointEvaluationQuery evaluation = mock(DecisionPointEvaluationQuery.class);
    private final DecisionPointApiMapper mapper = mock(DecisionPointApiMapper.class);
    private final MissionApiMapper missions = mock(MissionApiMapper.class);
    private final DecisionPointImages images = mock(DecisionPointImages.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final Factions factions = mock(Factions.class);
    private final DecisionPointDetailDto detail = mock(DecisionPointDetailDto.class);
    private final DecisionPoint point = DecisionPoint.builder().id(ID).version(3).name("SYN").build();

    private DecisionPointMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(ORGA);
        when(support.getFactions()).thenReturn(factions);
        when(support.getContextPath()).thenReturn("");
        when(factions.require("delphi-council")).thenReturn("delphi-council");
        when(mapper.toDetail(any(), any(), eq(""))).thenReturn(detail);
        when(images.choose(any(), anyList())).thenReturn(Optional.empty());
        tools = new DecisionPointMcpTools(query, command, evaluation, mapper, missions, images, support);
    }

    @Test
    void theSearchTakesTheFilterWithAndWithoutFactionAndState() {
        Page<DecisionPoint> page = new Page<>(List.of(point), 0, 20, 1);
        DecisionPointPageDto dto = mock(DecisionPointPageDto.class);
        when(query.search(any(), any(), eq(ORGA))).thenReturn(page);
        when(mapper.toPage(eq(page), any(), eq(""))).thenReturn(dto);

        assertThat(tools.decisionPointsSearch(null, null, null, null, null, null)).isSameAs(dto);
        assertThat(tools.decisionPointsSearch("delphi-council", "SYN", "rated", true, 1, 5)).isSameAs(dto);

        verify(query).search(new DecisionPointFilter(null, null, null, false), new PageRequest(0, 20), ORGA);
        verify(query).search(new DecisionPointFilter("SYN", "delphi-council", DecisionPointState.RATED, true),
                new PageRequest(1, 5), ORGA);
    }

    @Test
    void aDecisionPointIsShownOrNotFound() {
        when(query.findById(ID, true, ORGA)).thenReturn(Optional.of(point));

        assertThat(tools.decisionPointGet(ID, true)).isSameAs(detail);
        assertThatThrownBy(() -> tools.decisionPointGet(ID, null)).isInstanceOf(DecisionPointNotFoundException.class);
    }

    @Test
    void theEvaluationAndTheMissionsAreMapped() {
        DecisionPointEvaluation numbers = mock(DecisionPointEvaluation.class);
        DecisionPointEvaluationDto dto = mock(DecisionPointEvaluationDto.class);
        Page<Mission> page = new Page<>(List.of(), 0, 20, 0);
        MissionPageDto missionPage = mock(MissionPageDto.class);
        when(evaluation.evaluation(ID, ORGA)).thenReturn(numbers);
        when(mapper.toEvaluation(numbers)).thenReturn(dto);
        when(evaluation.missions(ID, new PageRequest(0, 20), ORGA)).thenReturn(page);
        when(missions.toPage(page, "")).thenReturn(missionPage);

        assertThat(tools.decisionPointEvaluation(ID)).isSameAs(dto);
        assertThat(tools.decisionPointMissions(ID, null, null)).isSameAs(missionPage);
    }

    @Test
    void theOutcomesTakeTheFilter() {
        UUID target = UUID.randomUUID();
        Page<OutcomeRow> rows = new Page<>(List.of(), 0, 20, 0);
        Page<OutcomeOperative> operatives = new Page<>(List.of(), 0, 20, 0);
        OutcomeRowPageDto rowPage = mock(OutcomeRowPageDto.class);
        OutcomeOperativePageDto operativePage = mock(OutcomeOperativePageDto.class);
        OutcomeFilter all = new OutcomeFilter(null, null, null);
        OutcomeFilter good = new OutcomeFilter(OutcomeLevel.GOOD, OutcomeSource.REPORT, target);
        when(evaluation.outcomes(ID, all, new PageRequest(0, 20), ORGA)).thenReturn(rows);
        when(evaluation.operatives(ID, good, new PageRequest(0, 20), ORGA)).thenReturn(operatives);
        when(mapper.toRowPage(rows)).thenReturn(rowPage);
        when(mapper.toOperativePage(operatives)).thenReturn(operativePage);

        assertThat(tools.decisionPointOutcomes(ID, null, null, null, null, null)).isSameAs(rowPage);
        assertThat(tools.decisionPointOperatives(ID, "good", "report", target, null, null)).isSameAs(operativePage);
    }

    @Test
    void aNewDecisionPointTakesAllFieldsInUtcAndHasNoVersion() {
        UUID image = UUID.randomUUID();
        DecisionPointWriteDto body = new DecisionPointWriteDto("SYN", "Short", "Long", image.toString(), START,
                START.plusDays(7), List.of("delphi-council"), "SYN entry", null);
        when(images.choose(eq(image.toString()), anyList())).thenReturn(Optional.of(image));
        when(query.newDecisionPoint(null)).thenReturn(point);
        when(command.create(any(), eq("SYN entry"), eq(ORGA))).thenReturn(point);

        assertThat(tools.decisionPointCreate(body)).isSameAs(detail);

        ArgumentCaptor<DecisionPoint> created = ArgumentCaptor.forClass(DecisionPoint.class);
        verify(command).create(created.capture(), eq("SYN entry"), eq(ORGA));
        assertThat(created.getValue().getVersion()).isNull();
        assertThat(created.getValue().getImage()).isEqualTo(image);
        assertThat(created.getValue().getEarliestStart().getOffset()).isEqualTo(ZoneOffset.UTC);
        assertThat(created.getValue().getTarget()).isAtSameInstantAs(START.plusDays(7));
        assertThat(created.getValue().getFactions()).containsExactly("delphi-council");
    }

    @Test
    void anUpdateKeepsTheMissingFieldsAndAnUnknownImageIsInvalid() {
        DecisionPointWriteDto body = new DecisionPointWriteDto("SYN", null, null, null, null, null, null, null,
                null);
        when(query.findById(ID, false, ORGA)).thenReturn(Optional.of(point));
        when(command.update(eq(ID), any(), isNull(), isNull(), eq(ORGA))).thenReturn(point);

        assertThat(tools.decisionPointUpdate(ID, body)).isSameAs(detail);

        doAnswer(invocation -> {
            invocation.<List<Violation>>getArgument(1).add(Violation.of("image", Violation.REQUIRED));
            return Optional.empty();
        }).when(images).choose(eq("unknown"), anyList());
        DecisionPointWriteDto unknown = new DecisionPointWriteDto("SYN", null, null, "unknown", null, null, null,
                null, null);
        assertThatThrownBy(() -> tools.decisionPointUpdate(ID, unknown))
                .isInstanceOf(InvalidDecisionPointException.class);
    }

    @Test
    void theRatingDeleteAndRestoreUseTheCaller() {
        DecisionPointRatingDto rating = new DecisionPointRatingDto(Map.of("delphi-council", 3), Map.of(), "Long",
                "SYN entry");
        when(command.rate(ID, rating.xp(), rating.expectedXp(), "Long", "SYN entry", ORGA)).thenReturn(point);
        when(command.restore(ID, ORGA)).thenReturn(point);

        assertThat(tools.decisionPointRate(ID, rating)).isSameAs(detail);
        assertThat(tools.decisionPointDelete(ID, ID.toString())).isEqualTo(ID.toString());
        assertThat(tools.decisionPointRestore(ID)).isSameAs(detail);
        verify(command).delete(ID, ORGA);
    }
}
