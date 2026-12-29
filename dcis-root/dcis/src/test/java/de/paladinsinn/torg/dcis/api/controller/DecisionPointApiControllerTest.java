/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.DecisionPointWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.DecisionPointApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.MissionApiMapper;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointCommand;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluationQuery;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.DecisionPointImages;
import de.paladinsinn.torg.dcis.support.Factions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The mapping of the request parameters and of the body of the decision points API to the use cases (ADR-062): blank
 * and missing filters, and a change that keeps the window and the factions of the stored decision point.
 */
class DecisionPointApiControllerTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-00000000d0a1");

    private final DecisionPointQuery query = mock(DecisionPointQuery.class);
    private final DecisionPointCommand command = mock(DecisionPointCommand.class);
    private final DecisionPointApiMapper mapper = mock(DecisionPointApiMapper.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final Factions factions = mock(Factions.class);
    private final DecisionPointImages images = mock(DecisionPointImages.class);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final OperativeCaller caller = OperativeCaller.anonymous();
    private DecisionPointApiController controller;

    @BeforeEach
    void setUp() {
        controller = new DecisionPointApiController(query, command, mock(DecisionPointEvaluationQuery.class), mapper,
                mock(MissionApiMapper.class), callers, factions, images);
        when(callers.from(auth)).thenReturn(caller);
    }

    @Test
    void blankAndMissingFiltersListEverything() {
        when(query.search(any(), any(), eq(caller))).thenReturn(new Page<>(List.of(), 0, 20, 0));
        when(factions.require("syn-faction")).thenReturn("syn-faction");
        ArgumentCaptor<DecisionPointFilter> filter = ArgumentCaptor.forClass(DecisionPointFilter.class);

        controller.list(null, null, null, false, 0, 20, auth, request);
        controller.list("syn-faction", " ", "due", true, 0, 500, auth, request);
        controller.list(null, "name", "open", false, 0, 20, auth, request);

        verify(query, org.mockito.Mockito.times(3)).search(filter.capture(), any(), eq(caller));
        assertThat(filter.getAllValues()).extracting(DecisionPointFilter::text).containsExactly(null, null, "name");
        assertThat(filter.getAllValues()).extracting(DecisionPointFilter::faction)
                .containsExactly(null, "syn-faction", null);
        assertThat(filter.getAllValues()).extracting(DecisionPointFilter::state)
                .containsExactly(null, DecisionPointState.DUE, DecisionPointState.OPEN);
    }

    @Test
    void aChangeWithoutWindowAndFactionsKeepsTheStoredOnes() {
        OffsetDateTime start = OffsetDateTime.of(2099, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        DecisionPoint stored = DecisionPoint.builder().id(ID).name("SYN old").earliestStart(start)
                .target(start.plusDays(1)).factions(Set.of("syn-faction")).build();
        when(query.findById(ID, false, caller)).thenReturn(Optional.of(stored));
        when(images.choose(any(), any())).thenReturn(Optional.empty());
        when(command.update(eq(ID), any(), any(), any(), eq(caller))).thenAnswer(invocation -> invocation.getArgument(1));
        ArgumentCaptor<DecisionPoint> changes = ArgumentCaptor.forClass(DecisionPoint.class);

        controller.update(ID, new DecisionPointWriteDto("SYN new", null, null, null, null, null, null, null, null),
                auth, request);
        controller.update(ID, new DecisionPointWriteDto("SYN new", null, null, null, start.plusDays(5),
                start.plusDays(9), List.of("syn-other"), null, null), auth, request);

        verify(command, org.mockito.Mockito.times(2)).update(eq(ID), changes.capture(), any(), any(), eq(caller));
        DecisionPoint kept = changes.getAllValues().get(0);
        assertThat(kept.getEarliestStart()).isEqualTo(start);
        assertThat(kept.getTarget()).isEqualTo(start.plusDays(1));
        assertThat(kept.getFactions()).containsExactly("syn-faction");
        DecisionPoint replaced = changes.getAllValues().get(1);
        assertThat(replaced.getEarliestStart()).isEqualTo(start.plusDays(5));
        assertThat(replaced.getTarget()).isEqualTo(start.plusDays(9));
        assertThat(replaced.getFactions()).containsExactly("syn-other");
    }
}
