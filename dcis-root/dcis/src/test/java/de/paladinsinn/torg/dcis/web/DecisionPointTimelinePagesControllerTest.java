/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.DecisionPointTimelineView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The timeline page of the decision points (ADR-062): it reads every page of the decision points that the reader may
 * see with the filter of the list (no deleted ones) and every faction, and it lets a failure of the query through to
 * the error handling instead of showing an empty timeline.
 */
class DecisionPointTimelinePagesControllerTest {
    private static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();

    private final DecisionPointQuery query = mock(DecisionPointQuery.class);
    private final FactionQuery factionQuery = mock(FactionQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final DecisionPointTimelineViewMapper mapper = mock(DecisionPointTimelineViewMapper.class);
    private final Authentication auth = mock(Authentication.class);
    private final MessageLocalizer t = TestLocalizer.create();
    private final Frame frame = new Frame(t, "", "f", null, List.of(), List.of(), true, true, null, null,
            "/history/timeline", List.of());
    private DecisionPointTimelinePagesController controller;

    @BeforeEach
    void setUp() {
        controller = new DecisionPointTimelinePagesController(query, factionQuery, callers, selection, views, mapper);
        when(callers.from(auth)).thenReturn(ANONYMOUS);
        when(views.frame(any(), any(), any())).thenReturn(frame);
    }

    @Test
    @SuppressWarnings("unchecked")
    void theTimelineReadsEveryVisibleDecisionPointAndEveryFaction() {
        DecisionPoint point = DecisionPoint.builder().id(UUID.randomUUID()).name("SYN").build();
        Faction faction = Faction.builder().slug("alpha").build();
        Faction duplicate = Faction.builder().slug("alpha").name("later").build();
        when(query.search(eq(DecisionPointFilter.all()), any(), eq(ANONYMOUS)))
                .thenReturn(new Page<>(List.of(point), 0, 1, 1));
        when(factionQuery.list(any())).thenReturn(new Page<>(List.of(faction, duplicate), 0, 2, 2));
        DecisionPointTimelineView view = new DecisionPointTimelineView(frame, "/history", List.of(), List.of(), 0, 0,
                "40.0rem");
        ArgumentCaptor<Map<String, Faction>> known = ArgumentCaptor.forClass(Map.class);
        when(mapper.timeline(eq(frame), eq(List.of(point)), known.capture(), any())).thenReturn(view);
        ConcurrentModel model = new ConcurrentModel();

        String page = controller.timeline(auth, new MockHttpServletRequest(), model);

        assertThat(page).isEqualTo("dcis/pages/decisionPointTimeline");
        assertThat(model.getAttribute("view")).isSameAs(view);
        assertThat(known.getValue()).containsExactly(Map.entry("alpha", faction));
        verify(mapper).timeline(eq(frame), anyList(), any(), any());
    }

    @Test
    void allPagesAreReadUntilTheTotalIsReached() {
        List<PageRequest> requests = new ArrayList<>();
        List<String> entries = DecisionPointTimelinePagesController.all(request -> {
            requests.add(request);
            return request.page() < 2 ? new Page<>(List.of("a" + request.page(), "b" + request.page()), request.page(),
                    request.size(), 5) : new Page<>(List.of("c"), request.page(), request.size(), 5);
        });

        assertThat(entries).containsExactly("a0", "b0", "a1", "b1", "c");
        assertThat(requests).extracting(PageRequest::size).containsOnly(DecisionPointTimelinePagesController.BATCH);
        assertThat(requests).extracting(PageRequest::page).containsExactly(0, 1, 2);
    }

    @Test
    void anEmptyPageStopsReadingEvenBeforeTheTotal() {
        List<String> entries = DecisionPointTimelinePagesController.all(request ->
                new Page<>(List.of(), request.page(), request.size(), 3));

        assertThat(entries).isEmpty();
    }

    @Test
    void aFailingQueryIsNoEmptyTimeline() {
        when(query.search(any(), any(), any())).thenThrow(new IllegalStateException("database down"));

        assertThatThrownBy(() -> controller.timeline(auth, new MockHttpServletRequest(), new ConcurrentModel()))
                .isInstanceOf(IllegalStateException.class);
    }
}
