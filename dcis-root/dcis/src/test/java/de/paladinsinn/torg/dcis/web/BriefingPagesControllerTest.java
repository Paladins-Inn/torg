/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidBriefingException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.RegistrationView;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.RelatedTileView;
import de.paladinsinn.torg.dcis.web.model.MissionTileView;
import de.paladinsinn.torg.dcis.web.model.BriefingDetailView;
import de.paladinsinn.torg.dcis.web.model.BriefingFormInput;
import de.paladinsinn.torg.dcis.web.model.BriefingFormView;
import de.paladinsinn.torg.dcis.web.model.BriefingListView;
import de.paladinsinn.torg.dcis.web.model.CalendarView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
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
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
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
 * Unit tests of {@link BriefingPagesController}: view names, model, status codes, redirects, and the domain objects
 * handed to the use cases. All ports are mocks; the view mapper returns marker views.
 */
class BriefingPagesControllerTest {
    private static final UUID ALICE = UUID.fromString("90000000-0000-4000-8000-000000000003");
    private static final UUID ORGA = UUID.fromString("90000000-0000-4000-8000-000000000011");
    private static final UUID BOB = UUID.fromString("90000000-0000-4000-8000-000000000002");
    private static final String FACTION = "delphi-council";
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-21T10:00:00Z");

    private BriefingQuery briefings;
    private BriefingCommand command;
    private MissionQuery missions;
    private DebriefQuery debriefs;
    private OperativeQuery operatives;
    private OperativeCallerFactory callers;
    private FactionSelection selection;
    private DcisViewMapper views;
    private BriefingViewMapper mapper;
    private FormDates dates;
    private BriefingPagesController controller;

    private final Authentication authentication = mock(Authentication.class);
    private final OperativeCaller commander = new OperativeCaller("alice", Set.of("COMMANDER"), ALICE);
    private final OperativeCaller manager = new OperativeCaller("orga", Set.of("ORGA"), ORGA);
    private final OperativeCaller player = new OperativeCaller("bob", Set.of(), BOB);
    private final Frame frame = mock(Frame.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final UUID briefingId = UUID.randomUUID();
    private final UUID missionId = UUID.randomUUID();
    private final Briefing briefing = Briefing.builder().id(briefingId).mission(missionId).faction(FACTION)
            .commander(ALICE).date(NOW).build();

    @BeforeEach
    void setUp() {
        briefings = mock(BriefingQuery.class);
        command = mock(BriefingCommand.class);
        missions = mock(MissionQuery.class);
        debriefs = mock(DebriefQuery.class);
        operatives = mock(OperativeQuery.class);
        callers = mock(OperativeCallerFactory.class);
        selection = mock(FactionSelection.class);
        views = mock(DcisViewMapper.class);
        mapper = mock(BriefingViewMapper.class);
        dates = mock(FormDates.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC);
        controller = new BriefingPagesController(briefings, command, missions, debriefs, operatives, callers,
                selection, views, mapper, dates, new CalendarMonths(dates, clock), TestLocalizer.create());
        when(selection.current(request)).thenReturn(FACTION);
        when(dates.zone()).thenReturn(ZoneId.of("UTC"));
        when(views.frame(any(), any(), any())).thenReturn(frame);
        when(callers.from(authentication)).thenReturn(commander);
        when(briefings.findByIdForRequest(eq(briefingId), any(), anyBoolean(), any()))
                .thenReturn(Optional.of(briefing));
    }

    private static <T> Page<T> page(final List<T> content) {
        return new Page<>(content, 0, 12, content.size());
    }

    private void mission(final String name) {
        when(missions.findByIdForRequest(eq(missionId), any(), anyBoolean(), any()))
                .thenReturn(Optional.of(Mission.builder().id(missionId).name(name).build()));
    }

    private void invalidOnCreateAndUpdate() {
        InvalidBriefingException invalid = new InvalidBriefingException(
                List.of(Violation.of("location", Violation.REQUIRED)));
        when(command.create(any(), any(), any())).thenThrow(invalid);
        when(command.update(any(), any(), any(), any(), any())).thenThrow(invalid);
    }

    // ---- list ----

    @Test
    void listShowsAllBriefingsWithMissionNames() {
        BriefingListView view = mock(BriefingListView.class);
        mission("Mission One");
        when(briefings.search(eq(FACTION), any(), any(), eq(commander))).thenReturn(page(List.of(briefing)));
        when(mapper.briefingList(any(), anyBoolean(), anyBoolean(), any(), any(), anyMap())).thenReturn(view);

        String name = controller.list(false, false, 1, authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/briefingList");
        assertThat(model.getAttribute("view")).isSameAs(view);
        ArgumentCaptor<BriefingFilter> filter = ArgumentCaptor.forClass(BriefingFilter.class);
        ArgumentCaptor<PageRequest> paging = ArgumentCaptor.forClass(PageRequest.class);
        verify(briefings).search(eq(FACTION), filter.capture(), paging.capture(), eq(commander));
        assertThat(filter.getValue()).isEqualTo(new BriefingFilter(null, null, null, null, false));
        assertThat(paging.getValue()).isEqualTo(new PageRequest(0, BriefingViewMapper.PAGE_SIZE));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<UUID, String>> names = ArgumentCaptor.forClass(Map.class);
        verify(mapper).briefingList(eq(frame), eq(false), eq(false), eq(commander), any(), names.capture());
        assertThat(names.getValue()).containsExactly(Map.entry(missionId, "Mission One"));
    }

    @Test
    void listFiltersByCommanderAndDeletedAndClampsPage() {
        BriefingListView view = mock(BriefingListView.class);
        when(callers.from(authentication)).thenReturn(manager);
        when(briefings.search(eq(FACTION), any(), any(), eq(manager))).thenReturn(page(List.of()));
        when(mapper.briefingList(any(), anyBoolean(), anyBoolean(), any(), any(), anyMap())).thenReturn(view);

        controller.list(true, true, 0, authentication, request, model);

        ArgumentCaptor<BriefingFilter> filter = ArgumentCaptor.forClass(BriefingFilter.class);
        ArgumentCaptor<PageRequest> paging = ArgumentCaptor.forClass(PageRequest.class);
        verify(briefings).search(eq(FACTION), filter.capture(), paging.capture(), eq(manager));
        assertThat(filter.getValue()).isEqualTo(new BriefingFilter(null, ORGA, null, null, true));
        assertThat(paging.getValue().page()).isZero();
        verify(mapper).briefingList(eq(frame), eq(true), eq(true), eq(manager), any(), anyMap());
    }

    @Test
    void listOmitsNamesOfMissionsThatAreNotVisible() {
        BriefingListView view = mock(BriefingListView.class);
        when(missions.findByIdForRequest(any(), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        when(briefings.search(eq(FACTION), any(), any(), eq(commander))).thenReturn(page(List.of(briefing)));
        when(mapper.briefingList(any(), anyBoolean(), anyBoolean(), any(), any(), anyMap())).thenReturn(view);

        controller.list(false, false, 1, authentication, request, model);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<UUID, String>> names = ArgumentCaptor.forClass(Map.class);
        verify(mapper).briefingList(any(), anyBoolean(), anyBoolean(), any(), any(), names.capture());
        assertThat(names.getValue()).isEmpty();
    }

    // ---- calendar ----

    @Test
    void calendarShowsTheGivenMonth() {
        CalendarView view = mock(CalendarView.class);
        when(briefings.search(eq(FACTION), any(), any(), eq(commander))).thenReturn(page(List.of(briefing)));
        when(mapper.calendar(any(), any(), any(), anyList(), anyMap())).thenReturn(view);

        String name = controller.calendar("2026-03", authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/briefingCalendar");
        assertThat(model.getAttribute("view")).isSameAs(view);
        ArgumentCaptor<BriefingFilter> filter = ArgumentCaptor.forClass(BriefingFilter.class);
        verify(briefings).search(eq(FACTION), filter.capture(), eq(new PageRequest(0, 200)), eq(commander));
        assertThat(filter.getValue().from()).isEqualTo(OffsetDateTime.parse("2026-03-01T00:00:00Z"));
        assertThat(filter.getValue().to()).isEqualTo(OffsetDateTime.parse("2026-04-01T00:00:00Z"));
        verify(mapper).calendar(eq(frame), eq(YearMonth.of(2026, 3)), eq(java.time.LocalDate.of(2026, 12, 21)),
                eq(List.of(briefing)), anyMap());
    }

    @Test
    void calendarFallsBackToTheCurrentMonthForInvalidOrMissingMonth() {
        CalendarView view = mock(CalendarView.class);
        when(briefings.search(eq(FACTION), any(), any(), eq(commander))).thenReturn(page(List.of()));
        when(mapper.calendar(any(), any(), any(), anyList(), anyMap())).thenReturn(view);

        controller.calendar("not-a-month", authentication, request, model);
        controller.calendar(null, authentication, request, new ConcurrentModel());

        verify(mapper, org.mockito.Mockito.times(2)).calendar(eq(frame), eq(YearMonth.of(2026, 12)), any(),
                anyList(), anyMap());
    }

    // ---- detail ----

    @Test
    void detailShowsTeamMineAndDebrief() {
        BriefingDetailView view = mock(BriefingDetailView.class);
        mission("Mission One");
        List<ParticipantTile> team = List.of(tile());
        Operative registrable = Operative.builder().id(UUID.randomUUID()).name("Mine").build();
        Operative registered = Operative.builder().id(UUID.randomUUID()).name("Already").build();
        List<Operative> mine = List.of(registrable, registered);
        Optional<Debrief> debrief = Optional.of(Debrief.builder().id(UUID.randomUUID()).build());
        when(briefings.participants(briefingId, "other", false, commander)).thenReturn(team);
        when(operatives.findByOwner(ALICE)).thenReturn(mine);
        when(briefings.mayRegister("other", briefingId, registrable.getId(), commander)).thenReturn(true);
        when(debriefs.findByBriefing(briefingId, "other", commander)).thenReturn(debrief);
        Operative addable = Operative.builder().id(UUID.randomUUID()).name("Addable").build();
        when(briefings.addableOperatives(briefingId, "other", commander)).thenReturn(List.of(addable));
        when(mapper.briefingDetail(any(), any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(view);

        String name = controller.detail(briefingId, "other", authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/briefingDetail");
        assertThat(model.getAttribute("view")).isSameAs(view);
        // the owner side covers every operative of the reader, also the registered one
        verify(mapper).briefingDetail(frame, briefing, "Mission One", team, List.of(registrable),
                Set.of(registrable.getId(), registered.getId()), List.of(addable), debrief, commander, List.of());
        verify(briefings).findByIdForRequest(briefingId, "other", false, commander);
    }

    @Test
    void detailOffersTheOperativesOfTheOtherFactionsAfterTheOwnOnes() {
        BriefingDetailView view = mock(BriefingDetailView.class);
        mission("Mission One");
        Operative own = Operative.builder().id(UUID.randomUUID()).name("Own").build();
        Operative guest = Operative.builder().id(UUID.randomUUID()).name("Guest").build();
        when(briefings.addableOperatives(briefingId, "other", commander)).thenReturn(List.of(own));
        when(briefings.addableOperativesOfOtherFactions(briefingId, "other", commander)).thenReturn(List.of(guest));
        when(mapper.briefingDetail(any(), any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(view);

        controller.detail(briefingId, "other", authentication, request, model);

        verify(mapper).briefingDetail(eq(frame), eq(briefing), any(), any(), any(), any(), eq(List.of(own, guest)),
                any(), eq(commander), any());
    }

    @Test
    void detailOfADeletedBriefingQueriesNeitherTeamNorDebrief() {
        BriefingDetailView view = mock(BriefingDetailView.class);
        Briefing deleted = briefing.toBuilder().deleted(NOW).build();
        when(callers.from(authentication)).thenReturn(manager);
        when(briefings.findByIdForRequest(briefingId, null, true, manager)).thenReturn(Optional.of(deleted));
        when(mapper.briefingDetail(any(), any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(view);

        controller.detail(briefingId, null, authentication, request, model);

        verify(briefings).participants(briefingId, null, true, manager);
        verify(debriefs, never()).findByBriefing(any(), any(), any());
        verify(mapper).briefingDetail(frame, deleted, null, List.of(), List.of(), Set.of(), List.of(),
                Optional.empty(), manager, List.of());
    }

    @Test
    void aHandlerWithoutReadAccessSeesTheNarrowRegistrationView() {
        BriefingDetailView view = mock(BriefingDetailView.class);
        RegistrationView registration = new RegistrationView(ActivityType.BRIEFING, briefingId, "Mission One",
                FACTION, NOW, "Somewhere", null);
        Operative mine = Operative.builder().id(UUID.randomUUID()).name("Mine").build();
        when(callers.from(authentication)).thenReturn(player);
        when(briefings.findByIdForRequest(briefingId, null, false, player)).thenReturn(Optional.empty());
        when(briefings.findForRegistration(briefingId, null, player)).thenReturn(Optional.of(registration));
        when(operatives.findByOwner(BOB)).thenReturn(List.of(mine));
        when(briefings.mayRegister(null, briefingId, mine.getId(), player)).thenReturn(true);
        when(mapper.briefingRegistration(any(), any(), any(), any())).thenReturn(view);

        String name = controller.detail(briefingId, null, authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/briefingDetail");
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(mapper).briefingRegistration(frame, registration, List.of(mine), List.of());
        verify(briefings, never()).participants(any(), any(), anyBoolean(), any());
    }

    @Test
    void anActionOnABriefingThatIsNeitherReadableNorRegistrableIsNotFound() {
        when(callers.from(authentication)).thenReturn(player);
        when(briefings.findByIdForRequest(briefingId, null, false, player)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.register(briefingId, null, UUID.randomUUID().toString(),
                authentication, request, response, model)).isInstanceOf(BriefingNotFoundException.class);

        verify(command, never()).register(any(), any(), any(), any());
    }

    @Test
    void aHandlerWithoutReadAccessMayStillRegister() {
        UUID operative = UUID.randomUUID();
        when(callers.from(authentication)).thenReturn(player);
        when(briefings.findByIdForRequest(briefingId, null, false, player)).thenReturn(Optional.empty());
        when(briefings.findForRegistration(briefingId, null, player)).thenReturn(Optional.of(
                new RegistrationView(ActivityType.BRIEFING, briefingId, "Mission One", FACTION, NOW, "Somewhere",
                        null)));

        String result = controller.register(briefingId, null, operative.toString(), authentication, request,
                response, model);

        assertThat(result).isEqualTo("redirect:/briefings/" + briefingId);
        verify(command).register(null, briefingId, operative, player);
    }

    @Test
    void detailOfAnUnknownBriefingIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(briefings.findByIdForRequest(eq(unknown), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.detail(unknown, null, authentication, request, model))
                .isInstanceOf(BriefingNotFoundException.class);
    }

    // ---- new ----

    @Test
    void newFormListsTheMissionsAndMarksTheChosenOne() {
        BriefingFormView view = mock(BriefingFormView.class);
        UUID other = UUID.randomUUID();
        // The form offers the missions that a briefing may choose now (use case).
        when(missions.selectableForBriefing(eq(FACTION), isNull(), eq(commander)))
                .thenReturn(List.of(Mission.builder().id(missionId).name("One").build(),
                        Mission.builder().id(other).name("Two").build()));
        when(mapper.briefingForm(any(), any(), any(), any(), any(), any())).thenReturn(view);

        String name = controller.newForm(missionId.toString(), authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/briefingForm");
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(mapper).briefingForm(frame, null, null,
                List.of(new Option(missionId.toString(), "One", true), new Option(other.toString(), "Two", false)),
                null, List.of());
    }

    @Test
    void newFormIsDeniedWithoutTheCommanderRole() {
        when(callers.from(authentication)).thenReturn(player);

        assertThatThrownBy(() -> controller.newForm(null, authentication, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void newFormIsAllowedForAManager() {
        when(callers.from(authentication)).thenReturn(manager);
        when(missions.search(any(), any(), any(), any())).thenReturn(page(List.of()));
        when(mapper.briefingForm(any(), any(), any(), any(), any(), any())).thenReturn(mock(BriefingFormView.class));

        assertThat(controller.newForm(null, authentication, request, model)).isEqualTo("dcis/pages/briefingForm");
    }

    // ---- create ----

    @Test
    void createSavesTheBriefingAndRedirects() {
        OffsetDateTime date = OffsetDateTime.parse("2026-03-01T18:00:00Z");
        when(dates.parse("2026-03-01T18:00")).thenReturn(Optional.of(date));
        when(command.create(any(), any(), any())).thenReturn(briefing);
        BriefingFormInput input = new BriefingFormInput(missionId.toString(), "other-faction", "2026-03-01T18:00",
                "Berlin", "7", "2", "created", null);

        String name = controller.create(input, authentication, request, response, model);

        assertThat(name).isEqualTo("redirect:/briefings/" + briefingId);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        ArgumentCaptor<Briefing> saved = ArgumentCaptor.forClass(Briefing.class);
        verify(command).create(saved.capture(), eq("created"), eq(commander));
        assertThat(saved.getValue().getMission()).isEqualTo(missionId);
        assertThat(saved.getValue().getFaction()).isEqualTo("other-faction");
        assertThat(saved.getValue().getDate()).isEqualTo(date);
        assertThat(saved.getValue().getLocation()).isEqualTo("Berlin");
        assertThat(saved.getValue().getMaxOperatives()).isEqualTo(7);
        assertThat(saved.getValue().getReservedPlaces()).isEqualTo(2);
    }

    @Test
    void createWithBlankFieldsStoresNulls() {
        when(command.create(any(), any(), any())).thenReturn(briefing);
        BriefingFormInput input = new BriefingFormInput(missionId.toString(), " ", " ", "", "5", "0", null, null);

        controller.create(input, authentication, request, response, model);

        ArgumentCaptor<Briefing> saved = ArgumentCaptor.forClass(Briefing.class);
        verify(command).create(saved.capture(), isNull(), eq(commander));
        assertThat(saved.getValue().getFaction()).isNull();
        assertThat(saved.getValue().getDate()).isNull();
        assertThat(saved.getValue().getLocation()).isNull();
    }

    @Test
    void createWithoutValidMissionOrDateRendersTheFormWithTwoErrors() {
        BriefingFormView view = mock(BriefingFormView.class);
        when(missions.search(any(), any(), any(), any())).thenReturn(page(List.of()));
        when(mapper.briefingForm(any(), any(), any(), any(), any(), any())).thenReturn(view);
        BriefingFormInput input = new BriefingFormInput("no-uuid", null, "garbage", null, "5", "0", null, null);

        String name = controller.create(input, authentication, request, response, model);

        assertThat(name).isEqualTo("dcis/pages/briefingForm");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(command, never()).create(any(), any(), any());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).briefingForm(eq(frame), isNull(), eq(input), any(), isNull(), errors.capture());
        assertThat(errors.getValue()).hasSize(2).doesNotContainNull();
    }

    @Test
    void createWithNullMissionIsRejected() {
        when(missions.search(any(), any(), any(), any())).thenReturn(page(List.of()));
        when(mapper.briefingForm(any(), any(), any(), any(), any(), any())).thenReturn(mock(BriefingFormView.class));

        controller.create(new BriefingFormInput(null, null, null, null, "5", "0", null, null), authentication, request,
                response, model);

        assertThat(response.getStatus()).isEqualTo(422);
        verify(command, never()).create(any(), any(), any());
    }

    @Test
    void createReportsTheViolationsOfTheUseCase() {
        BriefingFormView view = mock(BriefingFormView.class);
        invalidOnCreateAndUpdate();
        when(missions.search(any(), any(), any(), any())).thenReturn(page(List.of()));
        when(mapper.briefingForm(any(), any(), any(), any(), any(), any())).thenReturn(view);
        BriefingFormInput input = new BriefingFormInput(missionId.toString(), null, null, null, "5", "0", null, null);

        String name = controller.create(input, authentication, request, response, model);

        assertThat(name).isEqualTo("dcis/pages/briefingForm");
        assertThat(response.getStatus()).isEqualTo(422);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).briefingForm(eq(frame), isNull(), eq(input), any(), isNull(), errors.capture());
        assertThat(errors.getValue()).hasSize(1);
    }

    @Test
    void createIsDeniedWithoutTheCommanderRole() {
        when(callers.from(authentication)).thenReturn(player);

        assertThatThrownBy(() -> controller.create(new BriefingFormInput(null, null, null, null, "5", "0", null, null),
                authentication, request, response, model)).isInstanceOf(OperativeAccessDeniedException.class);
    }

    // ---- edit ----

    @Test
    void editFormShowsTheStoredBriefing() {
        BriefingFormView view = mock(BriefingFormView.class);
        mission("Mission One");
        when(mapper.briefingForm(any(), any(), any(), any(), any(), any())).thenReturn(view);

        String name = controller.editForm(briefingId, null, authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/briefingForm");
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(mapper).briefingForm(frame, briefing, null, List.of(), "Mission One", List.of());
    }

    @Test
    void editFormIsDeniedForOthers() {
        when(callers.from(authentication)).thenReturn(player);

        assertThatThrownBy(() -> controller.editForm(briefingId, null, authentication, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void editFormOfAnUnknownBriefingIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(briefings.findByIdForRequest(eq(unknown), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.editForm(unknown, null, authentication, request, model))
                .isInstanceOf(BriefingNotFoundException.class);
    }

    @Test
    void editUpdatesTheBriefingAndRedirects() {
        OffsetDateTime date = OffsetDateTime.parse("2026-03-01T18:00:00Z");
        when(dates.parse("2026-03-01T18:00")).thenReturn(Optional.of(date));
        BriefingFormInput input = new BriefingFormInput("ignored", "other-faction", "2026-03-01T18:00",
                "Hamburg", " 9 ", "4", "changed", 3);

        String name = controller.edit(briefingId, input, authentication, request, response, model);

        assertThat(name).isEqualTo("redirect:/briefings/" + briefingId);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        ArgumentCaptor<Briefing> changes = ArgumentCaptor.forClass(Briefing.class);
        // The form field faction is the new faction of the briefing, never a guard of the request (ADR-043).
        verify(command).update(isNull(), eq(briefingId), changes.capture(), eq("changed"), eq(commander));
        assertThat(changes.getValue().getMission()).isEqualTo(missionId);
        assertThat(changes.getValue().getFaction()).isEqualTo("other-faction");
        assertThat(changes.getValue().getDate()).isEqualTo(date);
        assertThat(changes.getValue().getLocation()).isEqualTo("Hamburg");
        assertThat(changes.getValue().getMaxOperatives()).isEqualTo(9);
        assertThat(changes.getValue().getReservedPlaces()).isEqualTo(4);
        assertThat(changes.getValue().getVersion()).isEqualTo(3);
    }

    @Test
    void editWithBlankOrMalformedPlacesRendersTheFormAndDoesNotUpdate() {
        mission("Mission One");
        when(mapper.briefingForm(any(), any(), any(), any(), any(), any())).thenReturn(mock(BriefingFormView.class));
        BriefingFormInput input = new BriefingFormInput(null, null, null, null, " ", "many", null, 1);

        controller.edit(briefingId, input, authentication, request, response, model);

        assertThat(response.getStatus()).isEqualTo(422);
        verify(command, never()).update(any(), any(), any(), any(), any());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).briefingForm(eq(frame), eq(briefing), eq(input), eq(List.of()), eq("Mission One"),
                errors.capture());
        assertThat(errors.getValue()).hasSize(2).doesNotContainNull();
    }

    @Test
    void editWithMissingPlacesIsRejectedToo() {
        mission("Mission One");
        when(mapper.briefingForm(any(), any(), any(), any(), any(), any())).thenReturn(mock(BriefingFormView.class));

        controller.edit(briefingId, new BriefingFormInput(null, null, null, null, null, null, null, 1),
                authentication, request, response, model);

        assertThat(response.getStatus()).isEqualTo(422);
        verify(command, never()).update(any(), any(), any(), any(), any());
    }

    @Test
    void editWithAnInvalidDateRendersTheFormAndDoesNotUpdate() {
        BriefingFormView view = mock(BriefingFormView.class);
        mission("Mission One");
        when(mapper.briefingForm(any(), any(), any(), any(), any(), any())).thenReturn(view);
        BriefingFormInput input = new BriefingFormInput(null, null, "garbage", null, "5", "0", null, 1);

        String name = controller.edit(briefingId, input, authentication, request, response, model);

        assertThat(name).isEqualTo("dcis/pages/briefingForm");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(command, never()).update(any(), any(), any(), any(), any());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).briefingForm(eq(frame), eq(briefing), eq(input), eq(List.of()), eq("Mission One"),
                errors.capture());
        assertThat(errors.getValue()).hasSize(1);
    }

    @Test
    void editReportsTheViolationsOfTheUseCase() {
        invalidOnCreateAndUpdate();
        when(mapper.briefingForm(any(), any(), any(), any(), any(), any())).thenReturn(mock(BriefingFormView.class));
        BriefingFormInput input = new BriefingFormInput(null, null, null, null, "5", "0", null, 1);

        String name = controller.edit(briefingId, input, authentication, request, response, model);

        assertThat(name).isEqualTo("dcis/pages/briefingForm");
        assertThat(response.getStatus()).isEqualTo(422);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).briefingForm(eq(frame), eq(briefing), eq(input), any(), any(), errors.capture());
        assertThat(errors.getValue()).hasSize(1);
    }

    @Test
    void editIsDeniedForOthers() {
        when(callers.from(authentication)).thenReturn(player);

        assertThatThrownBy(() -> controller.edit(briefingId,
                new BriefingFormInput(null, null, null, null, "5", "0", null, 1), authentication, request, response,
                model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    // ---- delete and restore ----

    @Test
    void deleteLeadsTheCommanderToTheListAndRestoreToTheBriefing() {
        // the commander does not read the deleted briefing, so the delete leads to the list (finding 6)
        assertThat(controller.delete(briefingId, "f", authentication, request))
                .isEqualTo("redirect:/briefings");
        assertThat(controller.restore(briefingId, "f", authentication, request))
                .isEqualTo("redirect:/briefings/" + briefingId);

        verify(command).delete("f", briefingId, commander);
        verify(command).restore("f", briefingId, commander);
    }

    @Test
    void deleteLeadsAManagerToTheDeletedBriefing() {
        when(callers.from(authentication)).thenReturn(manager);

        assertThat(controller.delete(briefingId, "f", authentication, request))
                .isEqualTo("redirect:/briefings/" + briefingId);

        verify(command).delete("f", briefingId, manager);
    }

    // ---- registration ----

    @Test
    void registerRedirectsOnSuccess() {
        UUID operative = UUID.randomUUID();

        String name = controller.register(briefingId, "f", operative.toString(), authentication, request, response,
                model);

        assertThat(name).isEqualTo("redirect:/briefings/" + briefingId);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        verify(command).register("f", briefingId, operative, commander);
    }

    @Test
    void addRedirectsOnSuccess() {
        UUID operative = UUID.randomUUID();

        String name = controller.add(briefingId, "f", operative.toString(), true, authentication, request, response,
                model);

        assertThat(name).isEqualTo("redirect:/briefings/" + briefingId);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        verify(command).add("f", briefingId, operative, true, commander);
    }

    @Test
    void addToAFullBriefingRendersTheDetailPageWithTheViolation() {
        BriefingDetailView view = mock(BriefingDetailView.class);
        UUID operative = UUID.randomUUID();
        when(command.add(any(), any(), any(), anyBoolean(), any())).thenThrow(
                new InvalidBriefingException(List.of(Violation.of("operative", Violation.BRIEFING_FULL))));
        when(mapper.briefingDetail(any(), any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(view);

        String name = controller.add(briefingId, null, operative.toString(), false, authentication, request, response,
                model);

        assertThat(name).isEqualTo("dcis/pages/briefingDetail");
        assertThat(response.getStatus()).isEqualTo(422);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).briefingDetail(eq(frame), eq(briefing), any(), any(), any(), any(), any(), any(),
                eq(commander),
                errors.capture());
        assertThat(errors.getValue()).hasSize(1);
    }

    @Test
    void addIsDeniedForOthers() {
        UUID operative = UUID.randomUUID();
        when(command.add(any(), any(), any(), anyBoolean(), any()))
                .thenThrow(new OperativeAccessDeniedException("p", briefingId));

        assertThatThrownBy(() -> controller.add(briefingId, null, operative.toString(), false, authentication, request,
                response, model)).isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void confirmPassesTheAcknowledgement() {
        UUID operative = UUID.randomUUID();

        String name = controller.confirm(briefingId, "f", operative.toString(), true, authentication, request,
                response, model);

        assertThat(name).isEqualTo("redirect:/briefings/" + briefingId);
        verify(command).confirm("f", briefingId, operative, true, commander);
    }

    @Test
    void declineRedirectsOnSuccess() {
        UUID operative = UUID.randomUUID();

        String name = controller.decline(briefingId, "f", operative.toString(), authentication, request, response,
                model);

        assertThat(name).isEqualTo("redirect:/briefings/" + briefingId);
        verify(command).decline("f", briefingId, operative, commander);
    }

    @Test
    void unregisterRedirectsOnSuccess() {
        UUID operative = UUID.randomUUID();

        String name = controller.unregister(briefingId, "f", operative.toString(), authentication, request,
                response, model);

        assertThat(name).isEqualTo("redirect:/briefings/" + briefingId);
        verify(command).unregister("f", briefingId, operative, commander);
    }

    @Test
    void anInvalidOperativeIdRendersTheDetailPageWithAnErrorAndNoCommand() {
        BriefingDetailView view = mock(BriefingDetailView.class);
        when(mapper.briefingDetail(any(), any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(view);

        String bad = controller.register(briefingId, null, "no-uuid", authentication, request, response, model);
        MockHttpServletResponse second = new MockHttpServletResponse();
        String missing = controller.decline(briefingId, null, null, authentication, request, second,
                new ConcurrentModel());

        assertThat(bad).isEqualTo("dcis/pages/briefingDetail");
        assertThat(missing).isEqualTo("dcis/pages/briefingDetail");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(second.getStatus()).isEqualTo(422);
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(command, never()).register(any(), any(), any(), any());
        verify(command, never()).decline(any(), any(), any(), any());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper, org.mockito.Mockito.times(2)).briefingDetail(any(), any(), any(), any(), any(), any(), any(),
                any(), any(), errors.capture());
        assertThat(errors.getAllValues()).allSatisfy(list -> assertThat(list).hasSize(1).doesNotContainNull());
    }

    @Test
    void aRejectedRegistrationRendersTheDetailPageWithTheViolations() {
        BriefingDetailView view = mock(BriefingDetailView.class);
        UUID operative = UUID.randomUUID();
        when(command.confirm(any(), any(), any(), anyBoolean(), any())).thenThrow(
                new InvalidBriefingException(List.of(Violation.of("operative", Violation.RETIRED))));
        when(mapper.briefingDetail(any(), any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(view);

        String name = controller.confirm(briefingId, null, operative.toString(), false, authentication, request,
                response, model);

        assertThat(name).isEqualTo("dcis/pages/briefingDetail");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(model.getAttribute("view")).isSameAs(view);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).briefingDetail(eq(frame), eq(briefing), any(), any(), any(), any(), any(), any(),
                eq(commander),
                errors.capture());
        assertThat(errors.getValue()).hasSize(1);
        assertThat(errors.getValue().get(0)).isNotBlank();
    }

    private ParticipantTile tile() {
        return new ParticipantTile(UUID.randomUUID(), "Op", FACTION, "core-earth", "Scout", null, null, null,
                false, false);
    }

    // ---- related mission tile ----

    @Test
    void theMissionTileFollowsTheChoiceOfTheFormAndStaysEmptyForAnUnknownMission() {
        Mission mission = Mission.builder().id(missionId).name("One").build();
        MissionTileView tile = new MissionTileView("/m", "One", null, "start", true, "", false);
        when(missions.findByIdForRequest(eq(missionId), isNull(), anyBoolean(), eq(commander)))
                .thenReturn(Optional.of(mission));
        when(mapper.missionTile(frame, mission)).thenReturn(tile);

        assertThat(controller.missionTile(missionId.toString(), authentication, request, model))
                .isEqualTo("dcis/fragments/relatedTile");
        assertThat(((RelatedTileView) model.getAttribute(RelatedTileView.ATTRIBUTE)).mission()).isSameAs(tile);

        controller.missionTile("no-id", authentication, request, model);
        assertThat(((RelatedTileView) model.getAttribute(RelatedTileView.ATTRIBUTE)).empty()).isTrue();
        when(missions.findByIdForRequest(eq(missionId), isNull(), anyBoolean(), eq(commander)))
                .thenReturn(Optional.empty());
        controller.missionTile(missionId.toString(), authentication, request, model);
        assertThat(((RelatedTileView) model.getAttribute(RelatedTileView.ATTRIBUTE)).empty()).isTrue();
    }

    @Test
    void theDetailPageShowsTheMissionTileBesideTheFacts() {
        Mission mission = Mission.builder().id(missionId).name("One").build();
        MissionTileView tile = new MissionTileView("/m", "One", null, "start", true, "", false);
        when(missions.findByIdForRequest(eq(missionId), any(), anyBoolean(), any())).thenReturn(Optional.of(mission));
        when(mapper.missionTile(frame, mission)).thenReturn(tile);
        when(mapper.briefingDetail(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(mock(BriefingDetailView.class));

        controller.detail(briefingId, null, authentication, request, model);

        assertThat(((RelatedTileView) model.getAttribute(RelatedTileView.ATTRIBUTE)).mission()).isSameAs(tile);
    }

    @Test
    void theMissionOptionsFollowTheDateAndKeepTheChosenMission() {
        OffsetDateTime date = NOW.plusDays(3);
        when(dates.parse("2026-12-24T10:00")).thenReturn(Optional.of(date));
        when(missions.selectableForBriefing(FACTION, date, commander))
                .thenReturn(List.of(Mission.builder().id(missionId).name("SYN Mission").build()));

        assertThat(controller.missionOptions("2026-12-24T10:00", missionId.toString(), authentication, request, model))
                .isEqualTo("dcis/fragments/selectOptions");
        @SuppressWarnings("unchecked")
        List<Option> options = (List<Option>) model.getAttribute("options");
        assertThat(options).extracting(Option::value, Option::selected)
                .containsExactly(tuple("", false),
                        tuple(missionId.toString(), true));
    }

    @Test
    void withoutAChosenMissionThePlaceholderIsSelected() {
        when(missions.selectableForBriefing(FACTION, null, commander)).thenReturn(List.of());

        controller.missionOptions(null, null, authentication, request, model);

        @SuppressWarnings("unchecked")
        List<Option> options = (List<Option>) model.getAttribute("options");
        assertThat(options).singleElement().satisfies(option -> assertThat(option.selected()).isTrue());
    }
}
