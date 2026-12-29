/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidMissionException;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The history fragments of missions, briefings, and debriefs: reading with the type filter, adding entries, the
 * handling of rejected entries with and without HTMX, and the 404 exceptions of missing data objects.
 */
class DataObjectHistoryPagesControllerTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID BRIEFING_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");

    private final MissionQuery missions = mock(MissionQuery.class);
    private final BriefingQuery briefings = mock(BriefingQuery.class);
    private final DebriefQuery debriefs = mock(DebriefQuery.class);
    private final HistoryQuery query = mock(HistoryQuery.class);
    private final HistoryCommand command = mock(HistoryCommand.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final MessageLocalizer t = TestLocalizer.create();
    private final DataObjectHistoryPagesController controller = new DataObjectHistoryPagesController(missions,
            briefings, debriefs, query, command, callers, views, t);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final OperativeCaller caller = new OperativeCaller("alice", Set.of("PLAYER"));
    private final Page<HistoryEntry> entries = new Page<>(List.of(), 0, OperativeHistoryPagesController.PAGE_SIZE, 0);
    private final Set<HistoryType> allowed = Set.of(HistoryType.PUBLIC);
    private final HistoryView history = mock(HistoryView.class);
    private final Mission mission = Mission.builder().id(ID).factions(Set.of("f")).build();
    private final Briefing briefing = Briefing.builder().id(BRIEFING_ID)
            .commander(UUID.fromString("90000000-0000-4000-8000-000000000003")).build();
    private final Debrief debrief = Debrief.builder().id(ID).briefing(BRIEFING_ID).build();

    @BeforeEach
    void setUp() {
        when(callers.from(auth)).thenReturn(caller);
        when(query.allowedTypes(caller)).thenReturn(allowed);
    }

    private PageRequest page(final int zeroBased) {
        return new PageRequest(zeroBased, OperativeHistoryPagesController.PAGE_SIZE);
    }

    @Test
    void theMissionHistoryFiltersByTypeAndPage() {
        when(missions.findByIdForRequest(ID, "f", false, caller)).thenReturn(Optional.of(mission));
        when(query.history(HistoryOwner.of(mission), HistoryType.PRIVATE, true, page(1), caller)).thenReturn(entries);
        when(views.history(request, "/missions/" + ID + "/history", caller, HistoryType.PRIVATE, true, entries,
                allowed, null, List.of())).thenReturn(history);

        String view = controller.missionHistory(ID, "f", "private", true, 2, auth, request, model);

        assertThat(view).isEqualTo("torg/history/history");
        assertThat(model.getAttribute("view")).isSameAs(history);
    }

    @Test
    void anUnknownTypeShowsAllTypes() {
        request.setContextPath("/ctx");
        when(missions.findByIdForRequest(ID, null, false, caller)).thenReturn(Optional.of(mission));
        when(query.history(HistoryOwner.of(mission), null, false, page(0), caller)).thenReturn(entries);
        when(views.history(request, "/ctx/missions/" + ID + "/history", caller, null, false, entries, allowed, null,
                List.of())).thenReturn(history);

        controller.missionHistory(ID, null, "bogus", false, 0, auth, request, model);

        assertThat(model.getAttribute("view")).isSameAs(history);
    }

    @Test
    void aMissingMissionIsNotFound() {
        assertThatThrownBy(() -> controller.missionHistory(ID, "f", null, false, 1, auth, request, model))
                .isInstanceOf(MissionNotFoundException.class);
        assertThatThrownBy(() -> controller.addToMission(ID, "f", "public", "x", null, auth, request, response, model))
                .isInstanceOf(MissionNotFoundException.class);
    }

    @Test
    void theBriefingHistoryIsOwnedByItsCommander() {
        when(briefings.findByIdForRequest(BRIEFING_ID, "f", false, caller)).thenReturn(Optional.of(briefing));
        when(query.history(HistoryOwner.of(briefing), HistoryType.SECRET, false, page(0), caller))
                .thenReturn(entries);
        when(views.history(request, "/briefings/" + BRIEFING_ID + "/history", caller, HistoryType.SECRET, false,
                entries, allowed, null, List.of())).thenReturn(history);

        String view = controller.briefingHistory(BRIEFING_ID, "f", "secret", false, 1, auth, request, model);

        assertThat(view).isEqualTo("torg/history/history");
        assertThat(model.getAttribute("view")).isSameAs(history);
    }

    @Test
    void aMissingBriefingIsNotFound() {
        assertThatThrownBy(() -> controller.briefingHistory(BRIEFING_ID, "f", null, false, 1, auth, request, model))
                .isInstanceOf(BriefingNotFoundException.class);
    }

    @Test
    void theDebriefHistoryIsOwnedByTheCommanderOfItsBriefing() {
        when(debriefs.findByIdForRequest(ID, "f", false, caller)).thenReturn(Optional.of(debrief));
        when(briefings.findByIdForRequest(BRIEFING_ID, "f", false, caller)).thenReturn(Optional.of(briefing));
        when(query.history(HistoryOwner.of(debrief, briefing), HistoryType.PUBLIC, false, page(0), caller))
                .thenReturn(entries);
        when(views.history(request, "/debriefs/" + ID + "/history", caller, HistoryType.PUBLIC, false, entries,
                allowed, null, List.of())).thenReturn(history);

        String view = controller.debriefHistory(ID, "f", "public", false, 1, auth, request, model);

        assertThat(view).isEqualTo("torg/history/history");
        assertThat(model.getAttribute("view")).isSameAs(history);
    }

    @Test
    void aMissingDebriefIsNotFound() {
        assertThatThrownBy(() -> controller.debriefHistory(ID, "f", null, false, 1, auth, request, model))
                .isInstanceOf(DebriefNotFoundException.class);
    }

    @Test
    void aDebriefWithoutItsBriefingIsNotFound() {
        when(debriefs.findByIdForRequest(ID, "f", false, caller)).thenReturn(Optional.of(debrief));

        assertThatThrownBy(() -> controller.debriefHistory(ID, "f", null, false, 1, auth, request, model))
                .isInstanceOf(BriefingNotFoundException.class);
    }

    @Test
    void anEntryIsAddedToTheMissionAndTheFragmentIsRefreshed() {
        when(missions.findByIdForRequest(ID, "f", false, caller)).thenReturn(Optional.of(mission));
        when(query.history(HistoryOwner.of(mission), null, false, page(0), caller)).thenReturn(entries);
        when(views.history(request, "/missions/" + ID + "/history", caller, null, false, entries, allowed, null,
                List.of())).thenReturn(history);

        String view = controller.addToMission(ID, "f", "public", "text", null, auth, request, response, model);

        assertThat(view).isEqualTo("torg/history/history");
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(model.getAttribute("view")).isSameAs(history);
        verify(command).add(HistoryOwner.of(mission), HistoryType.PUBLIC, "text", caller);
    }

    @Test
    void anEntryOfAnUnknownTypeIsPassedWithoutType() {
        when(missions.findByIdForRequest(ID, "f", false, caller)).thenReturn(Optional.of(mission));
        when(query.history(any(), any(), Mockito.anyBoolean(), any(), any())).thenReturn(entries);

        controller.addToMission(ID, "f", "bogus", "text", null, auth, request, response, model);

        verify(command).add(HistoryOwner.of(mission), null, "text", caller);
    }

    @Test
    void aRejectedEntryGets422WithoutHtmx() {
        Violation violation = Violation.of("data", Violation.REQUIRED);
        when(briefings.findByIdForRequest(BRIEFING_ID, "f", false, caller)).thenReturn(Optional.of(briefing));
        when(command.add(HistoryOwner.of(briefing), HistoryType.PRIVATE, "", caller))
                .thenThrow(new InvalidMissionException(List.of(violation)));
        when(query.history(HistoryOwner.of(briefing), null, false, page(0), caller)).thenReturn(entries);
        when(views.history(request, "/briefings/" + BRIEFING_ID + "/history", caller, null, false, entries, allowed,
                "", List.of(new HistoryForm.Error(HistoryForm.TEXT_INPUT,
                        ViolationMessages.message(violation, t))))).thenReturn(history);

        String view = controller.addToBriefing(BRIEFING_ID, "f", "private", "", null, auth, request, response, model);

        assertThat(view).isEqualTo("torg/history/history");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(model.getAttribute("view")).isSameAs(history);
    }

    @Test
    void aRejectedEntryKeepsStatus200ForHtmx() {
        Violation violation = Violation.of("data", Violation.REQUIRED);
        when(debriefs.findByIdForRequest(ID, "f", false, caller)).thenReturn(Optional.of(debrief));
        when(briefings.findByIdForRequest(BRIEFING_ID, "f", false, caller)).thenReturn(Optional.of(briefing));
        HistoryOwner owner = HistoryOwner.of(debrief, briefing);
        when(command.add(owner, HistoryType.SECRET, null, caller))
                .thenThrow(new InvalidMissionException(List.of(violation)));
        when(query.history(owner, null, false, page(0), caller)).thenReturn(entries);
        when(views.history(request, "/debriefs/" + ID + "/history", caller, null, false, entries, allowed, null,
                List.of(new HistoryForm.Error(HistoryForm.TEXT_INPUT,
                        ViolationMessages.message(violation, t))))).thenReturn(history);

        String view = controller.addToDebrief(ID, "f", "secret", null, "true", auth, request, response, model);

        assertThat(view).isEqualTo("torg/history/history");
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(model.getAttribute("view")).isSameAs(history);
    }

    @Test
    void anEntryIsAddedToTheBriefingAndTheDebrief() {
        when(briefings.findByIdForRequest(BRIEFING_ID, "f", false, caller)).thenReturn(Optional.of(briefing));
        when(debriefs.findByIdForRequest(ID, "f", false, caller)).thenReturn(Optional.of(debrief));
        when(query.history(any(), any(), Mockito.anyBoolean(), any(), any())).thenReturn(entries);

        controller.addToBriefing(BRIEFING_ID, "f", "public", "a", null, auth, request, response, model);
        controller.addToDebrief(ID, "f", "public", "b", null, auth, request, response, model);

        verify(command).add(HistoryOwner.of(briefing), HistoryType.PUBLIC, "a", caller);
        verify(command).add(HistoryOwner.of(debrief, briefing), HistoryType.PUBLIC, "b", caller);
    }

    @Test
    void aMissingBriefingOrDebriefCannotReceiveEntries() {
        assertThatThrownBy(() -> controller.addToBriefing(BRIEFING_ID, "f", "public", "a", null, auth, request,
                response, model)).isInstanceOf(BriefingNotFoundException.class);
        assertThatThrownBy(() -> controller.addToDebrief(ID, "f", "public", "a", null, auth, request, response,
                model)).isInstanceOf(DebriefNotFoundException.class);
    }
}
