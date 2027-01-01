/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidMissionException;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionShown;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.BriefingTileView;
import de.paladinsinn.torg.dcis.web.model.CalendarSectionView;
import de.paladinsinn.torg.dcis.web.model.CalendarView;
import de.paladinsinn.torg.dcis.web.model.MissionBriefingsView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Link;
import de.paladinsinn.torg.dcis.web.model.MissionDetailView;
import de.paladinsinn.torg.dcis.web.model.MissionFormInput;
import de.paladinsinn.torg.dcis.web.model.MissionFormView;
import de.paladinsinn.torg.dcis.web.model.MissionListView;
import de.paladinsinn.torg.dcis.web.model.ParticipantView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;
import org.springframework.web.servlet.View;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The mission pages: list, detail with the related briefings, operatives, and commanders, the create and edit forms,
 * the lifecycle actions, and the assignment of factions, for anonymous, player, judge, and orga callers.
 */
class MissionPagesControllerTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final OffsetDateTime START = OffsetDateTime.parse("2026-03-01T00:00:00Z");

    private final MissionQuery missions = mock(MissionQuery.class);
    private final MissionCommand command = mock(MissionCommand.class);
    private final BriefingQuery briefings = mock(BriefingQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final BriefingViewMapper mapper = mock(BriefingViewMapper.class);
    private final TileViewMapper tiles = mock(TileViewMapper.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC);
    private final FormDates dates = new FormDates(
            new UserTime(request -> ZoneId.of("UTC"), new TorgI18nProperties(), clock)
                .withZone(ZoneId.of("UTC"), java.util.Locale.UK));
    private final MissionPagesController controller = new MissionPagesController(missions, command, briefings,
            callers, selection, views, mapper, tiles, dates, TestLocalizer.create(),
            new ImageFields(mock(ImageCommand.class), TestLocalizer.create()), new CalendarMonths(dates, clock));
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final Frame frame = new Frame(null, "/ctx", "f", null, List.of(), List.of(), true, false, "alice", null,
            "/missions", List.of());
    private final MissionDetailView detailView = mock(MissionDetailView.class);
    private final MissionFormView formView = mock(MissionFormView.class);

    @BeforeEach
    void setUp() {
        when(selection.current(request)).thenReturn("f");
        when(views.frame(any(), any(), any())).thenReturn(frame);
        when(mapper.missionDetail(any(), any(), any(), anyList(), anyList(), anyList(), anyList()))
                .thenReturn(detailView);
        when(mapper.missionForm(any(), any(), anyBoolean(), any(), any(), anyList())).thenReturn(formView);
    }

    private OperativeCaller as(final String... roles) {
        OperativeCaller caller = new OperativeCaller("alice", Set.of(roles));
        when(callers.from(auth)).thenReturn(caller);
        return caller;
    }

    private OperativeCaller anonymous() {
        OperativeCaller caller = OperativeCaller.anonymous();
        when(callers.from(auth)).thenReturn(caller);
        return caller;
    }

    private static Mission mission(final String... factions) {
        return Mission.builder().id(ID).version(3).name("Operation Test").factions(new LinkedHashSet<>(List.of(factions)))
                .published(true).imageUrl("/images/mission").build();
    }

    private static MissionFormInput input(final String start, final String period, final List<String> factions) {
        return new MissionFormInput("  Name ", " ", start, period, true, "", "success", "", null, factions, "entry");
    }

    private void expectRedirect(final String result, final String path) {
        assertThat(result).isEqualTo("redirect:" + path);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
    }

    @Test
    void listSearchesTheSelectedFactionWithTheFilter() {
        OperativeCaller caller = anonymous();
        Page<Mission> found = new Page<>(List.of(), 0, 12, 0);
        MissionListView list = mock(MissionListView.class);
        when(missions.search(eq("f"), eq(new MissionFilter("text", true)),
                eq(new PageRequest(1, BriefingViewMapper.PAGE_SIZE)), eq(caller))).thenReturn(found);
        when(mapper.missionList(frame, "text", true, found, caller)).thenReturn(list);

        String view = controller.list("text", true, 2, auth, request, model);

        assertThat(view).isEqualTo("dcis/pages/missionList");
        assertThat(model.getAttribute("view")).isSameAs(list);
    }

    @Test
    void listTreatsABlankTextAndPageZeroAsNoFilter() {
        OperativeCaller caller = anonymous();
        Page<Mission> found = new Page<>(List.of(), 0, 12, 0);
        when(missions.search(eq("f"), eq(new MissionFilter(null, false)),
                eq(new PageRequest(0, BriefingViewMapper.PAGE_SIZE)), eq(caller))).thenReturn(found);

        controller.list(" ", false, 0, auth, request, model);

        verify(mapper).missionList(frame, null, false, found, caller);
    }

    @Test
    void anonymousCallersSeeTheDetailWithoutRelatedData() {
        OperativeCaller caller = anonymous();
        Mission mission = mission("a");
        when(missions.findByIdForRequest(ID, null, false, caller)).thenReturn(Optional.of(mission));

        String view = controller.detail(ID, null, auth, request, model);

        assertThat(view).isEqualTo("dcis/pages/missionDetail");
        assertThat(model.getAttribute("view")).isSameAs(detailView);
        verifyNoInteractions(briefings);
        verify(mapper).missionDetail(frame, mission, caller, List.of(), List.of(), List.of(), List.of());
    }

    @Test
    void signedInCallersSeeBriefingsOperativesAndCommandersOfAllFactionsOnce() {
        OperativeCaller caller = as("PLAYER");
        Mission mission = mission("a", "b");
        Briefing early = Briefing.builder().id(UUID.randomUUID()).build();
        Briefing late = Briefing.builder().id(UUID.randomUUID()).build();
        PageRequest related = new PageRequest(0, 50);
        when(missions.findByIdForRequest(ID, "a", false, caller)).thenReturn(Optional.of(mission));
        when(briefings.search("a", BriefingFilter.ofMission(ID), related, caller))
                .thenReturn(new Page<>(List.of(early), 0, 50, 1));
        when(briefings.search("b", BriefingFilter.ofMission(ID), related, caller))
                .thenReturn(new Page<>(List.of(late), 0, 50, 1));
        BriefingTileView earlyTile = new BriefingTileView("u1", "n", "2026-01-01", "l", null, null, "a", false, 2, null);
        BriefingTileView lateTile = new BriefingTileView("u2", "n", "2026-02-01", "l", null, null, "b", false, 2, null);
        when(tiles.briefing(frame, early, "Operation Test", "/images/mission")).thenReturn(earlyTile);
        when(tiles.briefing(frame, late, "Operation Test", "/images/mission")).thenReturn(lateTile);
        UUID own = UUID.randomUUID();
        UUID shared = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        ParticipantTile ownTile = tile(own);
        ParticipantTile sharedTile = tile(shared);
        ParticipantTile otherTile = tile(other);
        ParticipantView ownView = participant("own");
        ParticipantView sharedView = participant("shared");
        ParticipantView otherView = participant("other");
        when(briefings.operativesOfMission(ID, "a", caller)).thenReturn(List.of(ownTile, sharedTile));
        when(briefings.operativesOfMission(ID, "b", caller)).thenReturn(List.of(sharedTile, otherTile));
        when(tiles.participant(frame, ownTile)).thenReturn(ownView);
        when(tiles.participant(frame, sharedTile)).thenReturn(sharedView);
        when(tiles.participant(frame, otherTile)).thenReturn(otherView);
        // The commanders are user profiles (ADR-056): each one once, ordered by name regardless of the case, and a
        // profile with an unknown name shows a dash.
        UUID zed = UUID.fromString("90000000-0000-4000-8000-000000000021");
        UUID amy = UUID.fromString("90000000-0000-4000-8000-000000000022");
        UUID bob = UUID.fromString("90000000-0000-4000-8000-000000000023");
        UUID unnamed = UUID.fromString("90000000-0000-4000-8000-000000000024");
        when(briefings.commandersOfMission(ID, "a", caller))
                .thenReturn(List.of(new ProfileName(zed, "zed"), new ProfileName(amy, "amy")));
        when(briefings.commandersOfMission(ID, "b", caller)).thenReturn(List.of(new ProfileName(amy, "amy"),
                new ProfileName(bob, "Bob"), new ProfileName(unnamed, null)));

        controller.detail(ID, "a", auth, request, model);

        verify(mapper).missionDetail(frame, mission, caller, List.of(lateTile, earlyTile),
                List.of(ownView, sharedView, otherView),
                List.of(new Link("/ctx/user-profile/" + amy + "?tab=briefings", "amy"), new Link("/ctx/user-profile/" + bob + "?tab=briefings", "Bob"),
                        new Link("/ctx/user-profile/" + zed + "?tab=briefings", "zed"), new Link("/ctx/user-profile/" + unnamed + "?tab=briefings", "—")),
                List.of());
    }

    @Test
    void managersMayRequestDeletedMissionsOnTheDetailPage() {
        OperativeCaller caller = as("JUDGE");
        when(missions.findByIdForRequest(ID, null, true, caller)).thenReturn(Optional.of(mission()));
        when(briefings.operativesOfMission(any(), any(), any())).thenReturn(List.of());

        assertThat(controller.detail(ID, null, auth, request, model)).isEqualTo("dcis/pages/missionDetail");
    }

    @Test
    void anUnknownMissionIsNotFound() {
        as("PLAYER");
        assertThatThrownBy(() -> controller.detail(ID, "x", auth, request, model))
                .isInstanceOf(MissionNotFoundException.class);
    }

    @Test
    void newFormNeedsAManager() {
        as("PLAYER");

        assertThatThrownBy(() -> controller.newForm(auth, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void newFormShowsADraftToManagers() {
        OperativeCaller caller = as("ORGA");
        Mission draft = mission("f");
        when(missions.newMission(null)).thenReturn(draft);

        assertThat(controller.newForm(auth, request, model)).isEqualTo("dcis/pages/missionForm");

        assertThat(model.getAttribute("view")).isSameAs(formView);
        verify(mapper).missionForm(frame, draft, true, null, caller, List.of());
    }

    @Test
    void aJudgeDoesNotCreateMissions() {
        as("JUDGE");

        assertThatThrownBy(() -> controller.create(input("", "", null), auth, request, response, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> controller.newForm(auth, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(command);
    }

    @Test
    void createNeedsAManager() {
        as("PLAYER");

        assertThatThrownBy(() -> controller.create(input("", "", null), auth, request, response, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(command);
    }

    @Test
    void anOrgaCreatesAMissionFromTheForm() {
        OperativeCaller caller = as("ORGA");
        Mission saved = mission("f");
        ArgumentCaptor<Mission> captor = ArgumentCaptor.forClass(Mission.class);
        when(command.create(captor.capture(), eq("entry"), eq(caller))).thenReturn(saved);

        String result = controller.create(input("2026-03-01", " P3M ", List.of("x")), auth, request, response,
                model);

        expectRedirect(result, "/missions/" + ID);
        Mission built = captor.getValue();
        assertThat(built.getName()).isEqualTo("  Name ");
        assertThat(built.getDescription()).isNull();
        assertThat(built.isPublished()).isTrue();
        assertThat(built.getDriveThruUrl()).isNull();
        assertThat(built.getSuccessCriteria()).isEqualTo("success");
        assertThat(built.getGoodSuccessCriteria()).isNull();
        assertThat(built.getOutstandingSuccessCriteria()).isNull();
        assertThat(built.getStart()).isEqualTo(START);
        assertThat(built.getPeriod()).isEqualTo(Period.ofMonths(3));
        assertThat(built.getFactions()).containsExactly("x");
    }

    @Test
    void anOrgaAssignsTheFactionsOfTheForm() {
        OperativeCaller caller = as("ORGA");
        ArgumentCaptor<Mission> captor = ArgumentCaptor.forClass(Mission.class);
        when(command.create(captor.capture(), any(), eq(caller))).thenReturn(mission());

        controller.create(input(null, null, List.of("a", "b")), auth, request, response, model);

        assertThat(captor.getValue().getFactions()).containsExactlyInAnyOrder("a", "b");
        assertThat(captor.getValue().getStart()).isNull();
        assertThat(captor.getValue().getPeriod()).isNull();
    }

    @Test
    void anOrgaWithoutFactionsAssignsNone() {
        OperativeCaller caller = as("ADMIN");
        ArgumentCaptor<Mission> captor = ArgumentCaptor.forClass(Mission.class);
        when(command.create(captor.capture(), any(), eq(caller))).thenReturn(mission());

        controller.create(input(" ", "  ", null), auth, request, response, model);

        assertThat(captor.getValue().getFactions()).isEmpty();
    }

    @Test
    void anInvalidStartOrPeriodShowsTheFormWithoutCreating() {
        OperativeCaller caller = as("ORGA");
        Mission draft = mission("f");
        when(missions.newMission(null)).thenReturn(draft);
        MissionFormInput input = input("not a date", "xyz", null);

        String result = controller.create(input, auth, request, response, model);

        assertThat(result).isEqualTo("dcis/pages/missionForm");
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        verifyNoInteractions(command);
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.captor();
        verify(mapper).missionForm(eq(frame), eq(draft), eq(true), eq(input), eq(caller), errors.capture());
        assertThat(errors.getValue()).containsExactly(
                ViolationMessages.message(Violation.of("start", Violation.REQUIRED), TestLocalizer.create()),
                ViolationMessages.message(Violation.of("period", Violation.PERIOD), TestLocalizer.create()));
        assertThat(model.getAttribute("view")).isSameAs(formView);
    }

    @Test
    void aRejectedMissionShowsTheViolationsAgain() {
        OperativeCaller caller = as("ORGA");
        Mission draft = mission("f");
        when(missions.newMission(null)).thenReturn(draft);
        Violation violation = Violation.of("name", Violation.REQUIRED);
        when(command.create(any(), any(), eq(caller))).thenThrow(new InvalidMissionException(List.of(violation)));

        String result = controller.create(input(null, null, null), auth, request, response, model);

        assertThat(result).isEqualTo("dcis/pages/missionForm");
        assertThat(response.getStatus()).isEqualTo(422);
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.captor();
        verify(mapper).missionForm(eq(frame), eq(draft), eq(true), any(), eq(caller), errors.capture());
        assertThat(errors.getValue()).containsExactly(ViolationMessages.message(violation, TestLocalizer.create()));
    }

    @Test
    void editFormNeedsAManager() {
        as("PLAYER");

        assertThatThrownBy(() -> controller.editForm(ID, null, auth, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void editFormShowsTheStoredMission() {
        OperativeCaller caller = as("JUDGE");
        Mission mission = mission("f");
        when(missions.findByIdForRequest(ID, null, true, caller)).thenReturn(Optional.of(mission));

        assertThat(controller.editForm(ID, null, auth, request, model)).isEqualTo("dcis/pages/missionForm");

        verify(mapper).missionForm(frame, mission, false, null, caller, List.of());
        assertThat(model.getAttribute("view")).isSameAs(formView);
    }

    @Test
    void editFormOfAnUnknownMissionIsNotFound() {
        as("JUDGE");

        assertThatThrownBy(() -> controller.editForm(ID, "f", auth, request, model))
                .isInstanceOf(MissionNotFoundException.class);
    }

    @Test
    void aJudgeUpdatesAMissionAndItsFactions() {
        OperativeCaller caller = as("JUDGE");
        Mission stored = mission("a", "b");
        when(missions.findByIdForRequest(ID, "a", true, caller)).thenReturn(Optional.of(stored));
        ArgumentCaptor<Mission> captor = ArgumentCaptor.forClass(Mission.class);
        when(command.update(eq("a"), eq(ID), captor.capture(), any(), eq("entry"), eq(caller))).thenReturn(stored);

        String result = controller.edit(ID, "a", input(null, null, List.of("x")), auth, request, response, model);

        expectRedirect(result, "/missions/" + ID);
        assertThat(captor.getValue().getFactions()).containsExactly("x");
    }

    @Test
    void anOrgaUpdatesTheFactionsToo() {
        OperativeCaller caller = as("ORGA");
        Mission stored = mission("a");
        when(missions.findByIdForRequest(ID, null, true, caller)).thenReturn(Optional.of(stored));
        ArgumentCaptor<Mission> captor = ArgumentCaptor.forClass(Mission.class);
        when(command.update(isNull(), eq(ID), captor.capture(), any(), any(), eq(caller))).thenReturn(stored);

        controller.edit(ID, null, input(null, null, List.of("b")), auth, request, response, model);
        verify(command).update(isNull(), eq(ID), any(), eq(new MissionShown(false, Set.of())), any(), eq(caller));
        controller.edit(ID, null, new MissionFormInput("Name", null, null, "P1M", true, null, null, null, null,
                List.of("b"), null, true, List.of("a"), null, null, null, null, null, null, null), auth, request, response,
                model);
        verify(command).update(isNull(), eq(ID), any(), eq(new MissionShown(true, Set.of("a"))), any(), eq(caller));

        assertThat(captor.getValue().getFactions()).containsExactly("b");
    }

    @Test
    void aRejectedUpdateShowsTheStoredMissionAgain() {
        OperativeCaller caller = as("JUDGE");
        Mission stored = mission("a");
        when(missions.findByIdForRequest(ID, null, true, caller)).thenReturn(Optional.of(stored));
        when(command.update(any(), any(), any(), any(), any(), any()))
                .thenThrow(new InvalidMissionException(List.of(Violation.of("name", Violation.REQUIRED))));

        String result = controller.edit(ID, null, input(null, null, null), auth, request, response, model);

        assertThat(result).isEqualTo("dcis/pages/missionForm");
        assertThat(response.getStatus()).isEqualTo(422);
        verify(mapper).missionForm(eq(frame), eq(stored), eq(false), any(), eq(caller), anyList());
        verify(missions, never()).newMission(any());
    }

    @Test
    void editNeedsAManager() {
        as("PLAYER");

        assertThatThrownBy(() -> controller.edit(ID, null, input(null, null, null), auth, request, response, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void deleteAndRestoreRedirectToTheMission() {
        OperativeCaller caller = as("JUDGE");

        expectRedirect(controller.delete(ID, "a", auth, request), "/missions/" + ID);
        expectRedirect(controller.restore(ID, "a", auth, request), "/missions/" + ID);

        verify(command).delete("a", ID, caller);
        verify(command).restore("a", ID, caller);
    }

    @Test
    void deleteLeadsACommanderToTheList() {
        // a commander does not read the deleted mission, so the delete leads to the list (finding 6)
        OperativeCaller caller = as("COMMANDER");

        expectRedirect(controller.delete(ID, "a", auth, request), "/missions");

        verify(command).delete("a", ID, caller);
    }

    @Test
    void assigningFactionsRedirectsToTheMission() {
        OperativeCaller caller = as("ORGA");

        String result = controller.assignFactions(ID, "a", List.of("x", "y"), auth, request, response, model);

        expectRedirect(result, "/missions/" + ID);
        verify(command).assignFactions("a", ID, Set.of("x", "y"), caller);
    }

    @Test
    void assigningNoFactionsPassesAnEmptySet() {
        OperativeCaller caller = as("ORGA");

        controller.assignFactions(ID, null, null, auth, request, response, model);

        verify(command).assignFactions(null, ID, Set.of(), caller);
    }

    @Test
    void rejectedFactionsShowTheDetailPageWithTheErrors() {
        OperativeCaller caller = as("ORGA");
        Mission mission = mission("a");
        Violation violation = Violation.of("factions", Violation.UNKNOWN_FACTION);
        when(command.assignFactions(any(), any(), any(), any()))
                .thenThrow(new InvalidMissionException(List.of(violation)));
        when(missions.findByIdForRequest(ID, null, true, caller)).thenReturn(Optional.of(mission));
        when(briefings.operativesOfMission(any(), any(), any())).thenReturn(List.of());
        when(briefings.search(any(), any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 50, 0));

        String result = controller.assignFactions(ID, null, List.of("x"), auth, request, response, model);

        assertThat(result).isEqualTo("dcis/pages/missionDetail");
        assertThat(response.getStatus()).isEqualTo(422);
        verify(mapper).missionDetail(frame, mission, caller, List.of(), List.of(), List.of(),
                List.of(ViolationMessages.message(violation, TestLocalizer.create())));
    }

    // ---- the Briefings tab ----

    @Test
    void theBriefingsTabListsTheBriefingsOfAllFactionsLatestFirst() {
        OperativeCaller caller = as("PLAYER");
        Mission mission = mission("a", "b");
        Briefing early = Briefing.builder().id(UUID.randomUUID()).build();
        Briefing late = Briefing.builder().id(UUID.randomUUID()).build();
        PageRequest related = new PageRequest(0, 50);
        when(missions.findByIdForRequest(ID, null, false, caller)).thenReturn(Optional.of(mission));
        when(briefings.search("a", BriefingFilter.ofMission(ID), related, caller))
                .thenReturn(new Page<>(List.of(early), 0, 50, 1));
        when(briefings.search("b", BriefingFilter.ofMission(ID), related, caller))
                .thenReturn(new Page<>(List.of(late), 0, 50, 1));
        BriefingTileView earlyTile = new BriefingTileView("u1", "n", "2026-01-01", "l", null, null, "a", false, 2, null);
        BriefingTileView lateTile = new BriefingTileView("u2", "n", "2026-02-01", "l", null, null, "b", false, 2, null);
        when(tiles.briefing(frame, early, "Operation Test", "/images/mission")).thenReturn(earlyTile);
        when(tiles.briefing(frame, late, "Operation Test", "/images/mission")).thenReturn(lateTile);
        MissionBriefingsView list = mock(MissionBriefingsView.class);
        when(mapper.missionBriefings(frame, ID, List.of(lateTile, earlyTile))).thenReturn(list);

        String view = controller.briefings(ID, null, "list", "2026-03", auth, request, model);

        assertThat(view).isEqualTo("dcis/fragments/missionBriefings");
        assertThat(model.getAttribute("view")).isSameAs(list);
        controller.briefings(ID, null, null, null, auth, request, new ConcurrentModel());
        verify(mapper, org.mockito.Mockito.times(2)).missionBriefings(frame, ID, List.of(lateTile, earlyTile));
    }

    @Test
    void theBriefingsTabShowsTheCalendarOfTheMonthOfAllFactions() {
        OperativeCaller caller = as("PLAYER");
        Mission mission = mission("a", "b");
        Briefing first = Briefing.builder().id(UUID.randomUUID()).build();
        Briefing second = Briefing.builder().id(UUID.randomUUID()).build();
        when(missions.findByIdForRequest(ID, "a", false, caller)).thenReturn(Optional.of(mission));
        BriefingFilter march = new BriefingFilter(ID, null, OffsetDateTime.parse("2026-03-01T00:00:00Z"),
                OffsetDateTime.parse("2026-04-01T00:00:00Z"), false);
        when(briefings.search("a", march, new PageRequest(0, 200), caller))
                .thenReturn(new Page<>(List.of(first), 0, 200, 1));
        when(briefings.search("b", march, new PageRequest(0, 200), caller))
                .thenReturn(new Page<>(List.of(second), 0, 200, 1));
        CalendarView calendar = mock(CalendarView.class);
        CalendarSectionView section = mock(CalendarSectionView.class);
        String url = "/ctx/missions/" + ID + "/briefings?view=calendar";
        when(mapper.calendar(frame, YearMonth.of(2026, 3), LocalDate.of(2026, 12, 21), List.of(first, second),
                Map.of(ID, "Operation Test"), url)).thenReturn(calendar);
        when(mapper.missionCalendar(frame, ID, calendar)).thenReturn(section);

        String view = controller.briefings(ID, "a", "calendar", "2026-03", auth, request, model);

        assertThat(view).isEqualTo("dcis/fragments/calendarResults");
        assertThat(model.getAttribute("view")).isSameAs(section);
    }

    @Test
    void theBriefingsTabOfAnUnknownMissionIsNotFound() {
        OperativeCaller caller = as("PLAYER");
        when(missions.findByIdForRequest(ID, null, false, caller)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.briefings(ID, null, "calendar", null, auth, request, model))
                .isInstanceOf(MissionNotFoundException.class);
        verifyNoInteractions(briefings);
    }

    private static ParticipantTile tile(final UUID id) {
        return new ParticipantTile(id, "n", "f", "c", null, null, null, null, false, false);
    }

    private static ParticipantView participant(final String name) {
        return new ParticipantView("u", name, null, null, null, null, null, null, false, null, false);
    }
}
