/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.DebriefCommand;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDebriefException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.DebriefDetailView;
import de.paladinsinn.torg.dcis.web.model.DebriefFormInput;
import de.paladinsinn.torg.dcis.web.model.DebriefFormView;
import de.paladinsinn.torg.dcis.web.model.DebriefListView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;
import org.springframework.web.servlet.View;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link DebriefPagesController}: view names, model, status codes, redirects, the parsing of the form
 * parameters, and the domain objects handed to the use cases. All ports are mocks; the view mapper returns marker
 * views.
 */
class DebriefPagesControllerTest {
    private static final UUID ALICE = UUID.fromString("90000000-0000-4000-8000-000000000003");
    private static final String FACTION = "delphi-council";
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-21T10:00:00Z");

    private DebriefQuery debriefs;
    private DebriefCommand command;
    private BriefingQuery briefings;
    private MissionQuery missions;
    private OperativeQuery operatives;
    private OperativeCallerFactory callers;
    private FactionSelection selection;
    private DcisViewMapper views;
    private BriefingViewMapper mapper;
    private DebriefPagesController controller;

    private final Authentication authentication = mock(Authentication.class);
    private final OperativeCaller commander = new OperativeCaller("alice", Set.of("COMMANDER"), ALICE);
    private final OperativeCaller manager = new OperativeCaller("orga", Set.of("ORGA"));
    private final OperativeCaller player = new OperativeCaller("bob", Set.of());
    private final Frame frame = mock(Frame.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final UUID briefingId = UUID.randomUUID();
    private final UUID missionId = UUID.randomUUID();
    private final UUID debriefId = UUID.randomUUID();
    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final UUID third = UUID.randomUUID();
    private final Briefing briefing = Briefing.builder().id(briefingId).mission(missionId).faction(FACTION)
            .commander(ALICE).date(NOW).build();
    private final Debrief debrief = Debrief.builder().id(debriefId).briefing(briefingId)
            .success(OutcomeLevel.SUCCESS)
            .operativeDebrief(OperativeDebrief.builder().operative(first).success(OutcomeLevel.GOOD).build())
            .operativeDebrief(OperativeDebrief.builder().operative(second).build())
            .build();

    @BeforeEach
    void setUp() {
        debriefs = mock(DebriefQuery.class);
        command = mock(DebriefCommand.class);
        briefings = mock(BriefingQuery.class);
        missions = mock(MissionQuery.class);
        operatives = mock(OperativeQuery.class);
        callers = mock(OperativeCallerFactory.class);
        selection = mock(FactionSelection.class);
        views = mock(DcisViewMapper.class);
        mapper = mock(BriefingViewMapper.class);
        controller = new DebriefPagesController(debriefs, command, briefings, missions, operatives, callers,
                selection, views, mapper, TestLocalizer.create());
        when(selection.current(request)).thenReturn(FACTION);
        when(views.frame(any(), any(), any())).thenReturn(frame);
        when(callers.from(authentication)).thenReturn(commander);
        when(briefings.findByIdForRequest(eq(briefingId), any(), anyBoolean(), any()))
                .thenReturn(Optional.of(briefing));
        when(debriefs.findByIdForRequest(eq(debriefId), any(), anyBoolean(), any()))
                .thenReturn(Optional.of(debrief));
        when(missions.findByIdForRequest(eq(missionId), any(), anyBoolean(), any()))
                .thenReturn(Optional.of(Mission.builder().id(missionId).name("Mission One").build()));
        when(briefings.participants(eq(briefingId), any(), any())).thenReturn(List.of(
                tile(first, ParticipationStatus.CONFIRMED),
                tile(second, ParticipationStatus.CONFIRMED),
                tile(third, ParticipationStatus.TENTATIVE)));
    }

    private static ParticipantTile tile(final UUID operative, final ParticipationStatus status) {
        return new ParticipantTile(operative, "Op", FACTION, "core-earth", "Scout", null, null, status, false,
                false);
    }

    private List<ParticipantTile> confirmedTeam() {
        return List.of(tile(first, ParticipationStatus.CONFIRMED), tile(second, ParticipationStatus.CONFIRMED));
    }

    private Map<String, String> params() {
        Map<String, String> params = new HashMap<>();
        params.put("success", "Good");
        params.put("description", "Fine");
        params.put("historyEntry", "history");
        params.put("success." + first, "outstanding");
        params.put("description." + first, " ");
        params.put("success." + second, "bogus");
        params.put("description." + second, "Second text");
        params.put("success." + third, "success");
        params.put("unrelated", "x");
        return params;
    }

    // ---- list ----

    @Test
    void listResolvesBriefingsAndMissionNames() {
        DebriefListView view = mock(DebriefListView.class);
        when(debriefs.search(eq(FACTION), any(), any(), eq(commander)))
                .thenReturn(new Page<>(List.of(debrief), 0, 12, 1));
        when(mapper.debriefList(any(), anyBoolean(), any(), any(), anyMap(), anyMap())).thenReturn(view);

        String name = controller.list(false, 1, authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/debriefList");
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(debriefs).search(eq(FACTION), eq(new DebriefFilter(null, false)),
                eq(new PageRequest(0, BriefingViewMapper.PAGE_SIZE)), eq(commander));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<UUID, Briefing>> byId = ArgumentCaptor.forClass(Map.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<UUID, String>> names = ArgumentCaptor.forClass(Map.class);
        verify(mapper).debriefList(eq(frame), eq(false), eq(commander), any(), byId.capture(), names.capture());
        assertThat(byId.getValue()).containsExactly(Map.entry(briefingId, briefing));
        assertThat(names.getValue()).containsExactly(Map.entry(missionId, "Mission One"));
    }

    @Test
    void listSkipsDebriefsWhoseBriefingCannotBeFound() {
        UUID orphan = UUID.randomUUID();
        Debrief lost = Debrief.builder().id(UUID.randomUUID()).briefing(orphan).build();
        when(callers.from(authentication)).thenReturn(manager);
        when(briefings.findByIdForRequest(eq(orphan), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        when(debriefs.search(eq(FACTION), any(), any(), eq(manager)))
                .thenReturn(new Page<>(List.of(lost), 0, 12, 1));
        when(mapper.debriefList(any(), anyBoolean(), any(), any(), anyMap(), anyMap()))
                .thenReturn(mock(DebriefListView.class));

        controller.list(true, 0, authentication, request, model);

        verify(debriefs).search(eq(FACTION), eq(new DebriefFilter(null, true)), eq(new PageRequest(0, 12)),
                eq(manager));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<UUID, Briefing>> byId = ArgumentCaptor.forClass(Map.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<UUID, String>> names = ArgumentCaptor.forClass(Map.class);
        verify(mapper).debriefList(eq(frame), eq(true), eq(manager), any(), byId.capture(), names.capture());
        assertThat(byId.getValue()).isEmpty();
        assertThat(names.getValue()).isEmpty();
    }

    @Test
    void listOmitsTheNameOfAMissionThatIsNotVisible() {
        when(missions.findByIdForRequest(any(), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        when(debriefs.search(eq(FACTION), any(), any(), eq(commander)))
                .thenReturn(new Page<>(List.of(debrief), 0, 12, 1));
        when(mapper.debriefList(any(), anyBoolean(), any(), any(), anyMap(), anyMap()))
                .thenReturn(mock(DebriefListView.class));

        controller.list(false, 1, authentication, request, model);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<UUID, Briefing>> byId = ArgumentCaptor.forClass(Map.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<UUID, String>> names = ArgumentCaptor.forClass(Map.class);
        verify(mapper).debriefList(any(), anyBoolean(), any(), any(), byId.capture(), names.capture());
        assertThat(byId.getValue()).containsKey(briefingId);
        assertThat(names.getValue()).isEmpty();
    }

    // ---- detail ----

    @Test
    void detailCollectsTheKnownOperativesOfTheTeam() {
        DebriefDetailView view = mock(DebriefDetailView.class);
        Operative known = Operative.builder().id(first).name("Known").build();
        when(operatives.findById(first)).thenReturn(Optional.of(known));
        when(operatives.findById(second)).thenReturn(Optional.empty());
        when(mapper.debriefDetail(any(), any(), any(), any(), anyMap(), any(), any())).thenReturn(view);

        String name = controller.detail(debriefId, "other", authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/debriefDetail");
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(debriefs).findByIdForRequest(debriefId, "other", false, commander);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<UUID, Operative>> known2 = ArgumentCaptor.forClass(Map.class);
        verify(mapper).debriefDetail(eq(frame), eq(debrief), eq(briefing), eq("Mission One"), known2.capture(),
                eq(commander), eq(List.of()));
        assertThat(known2.getValue()).containsExactly(Map.entry(first, known));
    }

    @Test
    void detailPassesNoMissionNameIfTheMissionIsNotVisible() {
        when(missions.findByIdForRequest(any(), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        when(mapper.debriefDetail(any(), any(), any(), any(), anyMap(), any(), any()))
                .thenReturn(mock(DebriefDetailView.class));

        controller.detail(debriefId, null, authentication, request, model);

        verify(mapper).debriefDetail(eq(frame), eq(debrief), eq(briefing), isNull(), anyMap(), eq(commander),
                eq(List.of()));
    }

    @Test
    void detailOfAnUnknownDebriefIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(debriefs.findByIdForRequest(eq(unknown), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.detail(unknown, null, authentication, request, model))
                .isInstanceOf(DebriefNotFoundException.class);
    }

    @Test
    void detailWithoutItsBriefingIsNotFound() {
        when(briefings.findByIdForRequest(eq(briefingId), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.detail(debriefId, null, authentication, request, model))
                .isInstanceOf(BriefingNotFoundException.class);
    }

    // ---- new ----

    @Test
    void newFormListsOnlyTheConfirmedParticipants() {
        DebriefFormView view = mock(DebriefFormView.class);
        when(mapper.debriefForm(any(), any(), any(), any(), any(), anyList(), anyList())).thenReturn(view);

        String name = controller.newForm(briefingId, "other", authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/debriefForm");
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(briefings).findByIdForRequest(briefingId, "other", false, commander);
        verify(mapper).debriefForm(frame, briefing, "Mission One", null, null, confirmedTeam(), List.of());
    }

    @Test
    void newFormOfAnUnknownBriefingIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(briefings.findByIdForRequest(eq(unknown), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.newForm(unknown, null, authentication, request, model))
                .isInstanceOf(BriefingNotFoundException.class);
    }

    @Test
    void newFormIsDeniedForOthers() {
        when(callers.from(authentication)).thenReturn(player);

        assertThatThrownBy(() -> controller.newForm(briefingId, null, authentication, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void newFormIsAllowedForAManager() {
        when(callers.from(authentication)).thenReturn(manager);
        when(mapper.debriefForm(any(), any(), any(), any(), any(), anyList(), anyList()))
                .thenReturn(mock(DebriefFormView.class));

        assertThat(controller.newForm(briefingId, null, authentication, request, model))
                .isEqualTo("dcis/pages/debriefForm");
    }

    // ---- create ----

    @Test
    void createBuildsTheDebriefFromTheConfirmedParticipantsAndRedirects() {
        when(command.create(any(), any(), any(), any(), any())).thenReturn(debrief);

        String name = controller.create(briefingId, "other", params(), authentication, request, response, model);

        assertThat(name).isEqualTo("redirect:/debriefs/" + debriefId);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        ArgumentCaptor<Debrief> built = ArgumentCaptor.forClass(Debrief.class);
        verify(command).create(eq("other"), eq(briefingId), built.capture(), eq("history"), eq(commander));
        Debrief value = built.getValue();
        assertThat(value.getSuccess()).isEqualTo(OutcomeLevel.GOOD);
        assertThat(value.getDescription()).isEqualTo("Fine");
        assertThat(value.getTeam()).hasSize(2);
        OperativeDebrief one = value.of(first).orElseThrow();
        assertThat(one.getSuccess()).isEqualTo(OutcomeLevel.OUTSTANDING);
        assertThat(one.getDescription()).isNull();
        OperativeDebrief two = value.of(second).orElseThrow();
        assertThat(two.getSuccess()).isNull();
        assertThat(two.getDescription()).isEqualTo("Second text");
        assertThat(value.of(third)).isEmpty();
    }

    @Test
    void createAcceptsAFailedDebriefAndAFailedOperative() {
        when(command.create(any(), any(), any(), any(), any())).thenReturn(debrief);
        Map<String, String> params = params();
        params.put("success", "failed");
        params.put("success." + first, "FAILED");

        controller.create(briefingId, "other", params, authentication, request, response, model);

        ArgumentCaptor<Debrief> built = ArgumentCaptor.forClass(Debrief.class);
        verify(command).create(eq("other"), eq(briefingId), built.capture(), eq("history"), eq(commander));
        assertThat(built.getValue().getSuccess()).isEqualTo(OutcomeLevel.FAILED);
        assertThat(built.getValue().of(first).orElseThrow().getSuccess()).isEqualTo(OutcomeLevel.FAILED);
    }

    @Test
    void createWithoutFieldsStoresNulls() {
        when(command.create(any(), any(), any(), any(), any())).thenReturn(debrief);

        controller.create(briefingId, null, new HashMap<>(), authentication, request, response, model);

        ArgumentCaptor<Debrief> built = ArgumentCaptor.forClass(Debrief.class);
        verify(command).create(isNull(), eq(briefingId), built.capture(), isNull(), eq(commander));
        assertThat(built.getValue().getSuccess()).isNull();
        assertThat(built.getValue().getDescription()).isNull();
        assertThat(built.getValue().of(first).orElseThrow().getSuccess()).isNull();
    }

    @Test
    void createReportsTheViolationsOfTheUseCase() {
        DebriefFormView view = mock(DebriefFormView.class);
        when(command.create(any(), any(), any(), any(), any())).thenThrow(
                new InvalidDebriefException(List.of(Violation.of("success", Violation.REQUIRED))));
        when(mapper.debriefForm(any(), any(), any(), any(), any(), anyList(), anyList())).thenReturn(view);

        String name = controller.create(briefingId, null, params(), authentication, request, response, model);

        assertThat(name).isEqualTo("dcis/pages/debriefForm");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(model.getAttribute("view")).isSameAs(view);
        ArgumentCaptor<DebriefFormInput> input = ArgumentCaptor.forClass(DebriefFormInput.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).debriefForm(eq(frame), eq(briefing), eq("Mission One"), isNull(), input.capture(),
                eq(confirmedTeam()), errors.capture());
        assertThat(errors.getValue()).hasSize(1);
        assertThat(input.getValue().success()).isEqualTo("Good");
        assertThat(input.getValue().description()).isEqualTo("Fine");
        assertThat(input.getValue().historyEntry()).isEqualTo("history");
        assertThat(input.getValue().memberSuccess()).containsEntry(first.toString(), "outstanding")
                .containsEntry(third.toString(), "success").hasSize(3);
        assertThat(input.getValue().memberDescription()).containsEntry(second.toString(), "Second text").hasSize(2);
    }

    @Test
    void anErrorOfAnOperativeWithoutAnInputHasNoLink() {
        when(command.create(any(), any(), any(), any(), any())).thenThrow(new InvalidDebriefException(
                List.of(Violation.of("team[" + debriefId + "].operative", Violation.NOT_A_PARTICIPANT))));

        controller.create(briefingId, null, params(), authentication, request, response, model);

        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(((FormErrors) model.getAttribute(FormErrors.ATTRIBUTE)).links()).isEmpty();
    }

    @Test
    void createIsDeniedForOthers() {
        when(callers.from(authentication)).thenReturn(player);

        assertThatThrownBy(() -> controller.create(briefingId, null, params(), authentication, request, response,
                model)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(command, never()).create(any(), any(), any(), any(), any());
    }

    // ---- edit ----

    @Test
    void editFormShowsTheStoredDebrief() {
        DebriefFormView view = mock(DebriefFormView.class);
        when(mapper.debriefForm(any(), any(), any(), any(), any(), anyList(), anyList())).thenReturn(view);

        String name = controller.editForm(debriefId, "other", authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/debriefForm");
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(mapper).debriefForm(frame, briefing, "Mission One", debrief, null, confirmedTeam(), List.of());
    }

    @Test
    void editFormIsDeniedForOthers() {
        when(callers.from(authentication)).thenReturn(player);

        assertThatThrownBy(() -> controller.editForm(debriefId, null, authentication, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void editFormOfAnUnknownDebriefIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(debriefs.findByIdForRequest(eq(unknown), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.editForm(unknown, null, authentication, request, model))
                .isInstanceOf(DebriefNotFoundException.class);
    }

    @Test
    void editUpdatesTheDebriefWithTheSubmittedVersionAndRedirects() {
        Map<String, String> params = params();
        params.put("version", " 4 ");

        String name = controller.edit(debriefId, "other", params, authentication, request, response, model);

        assertThat(name).isEqualTo("redirect:/debriefs/" + debriefId);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        ArgumentCaptor<Debrief> changes = ArgumentCaptor.forClass(Debrief.class);
        verify(command).update(eq("other"), eq(debriefId), changes.capture(), eq("history"), eq(commander));
        assertThat(changes.getValue().getVersion()).isEqualTo(4);
        assertThat(changes.getValue().getSuccess()).isEqualTo(OutcomeLevel.GOOD);
        assertThat(changes.getValue().getTeam()).hasSize(2);
    }

    @Test
    void editTreatsMissingBlankAndInvalidVersionsAsNull() {
        Map<String, String> missing = params();
        Map<String, String> blank = params();
        blank.put("version", "  ");
        Map<String, String> invalid = params();
        invalid.put("version", "abc");

        controller.edit(debriefId, null, missing, authentication, request, response, model);
        controller.edit(debriefId, null, blank, authentication, request, response, model);
        controller.edit(debriefId, null, invalid, authentication, request, response, model);

        ArgumentCaptor<Debrief> changes = ArgumentCaptor.forClass(Debrief.class);
        verify(command, org.mockito.Mockito.times(3)).update(any(), eq(debriefId), changes.capture(), any(), any());
        assertThat(changes.getAllValues()).allSatisfy(changed -> assertThat(changed.getVersion()).isNull());
    }

    @Test
    void editReportsTheViolationsOfTheUseCase() {
        DebriefFormView view = mock(DebriefFormView.class);
        when(command.update(any(), any(), any(), any(), any())).thenThrow(
                new InvalidDebriefException(List.of(Violation.of("success", Violation.REQUIRED))));
        when(mapper.debriefForm(any(), any(), any(), any(), any(), anyList(), anyList())).thenReturn(view);

        String name = controller.edit(debriefId, null, params(), authentication, request, response, model);

        assertThat(name).isEqualTo("dcis/pages/debriefForm");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(model.getAttribute("view")).isSameAs(view);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).debriefForm(eq(frame), eq(briefing), eq("Mission One"), eq(debrief), any(DebriefFormInput.class),
                eq(confirmedTeam()), errors.capture());
        assertThat(errors.getValue()).hasSize(1);
    }

    @Test
    void editIsDeniedForOthers() {
        when(callers.from(authentication)).thenReturn(player);

        assertThatThrownBy(() -> controller.edit(debriefId, null, params(), authentication, request, response,
                model)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(command, never()).update(any(), any(), any(), any(), any());
    }

    // ---- delete and restore ----

    @Test
    void deleteLeadsTheCommanderToTheListAndRestoreToTheDebrief() {
        // the commander does not read the deleted debrief, so the delete leads to the list (finding 6)
        assertThat(controller.delete(debriefId, "f", authentication, request))
                .isEqualTo("redirect:/debriefs");
        assertThat(controller.restore(debriefId, "f", authentication, request))
                .isEqualTo("redirect:/debriefs/" + debriefId);

        verify(command).delete("f", debriefId, commander);
        verify(command).restore("f", debriefId, commander);
    }

    @Test
    void deleteLeadsAManagerToTheDeletedDebrief() {
        when(callers.from(authentication)).thenReturn(manager);

        assertThat(controller.delete(debriefId, "f", authentication, request))
                .isEqualTo("redirect:/debriefs/" + debriefId);

        verify(command).delete("f", debriefId, manager);
    }
}
