/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidReportException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.RegistrationView;
import de.paladinsinn.torg.dcis.application.port.in.ReportCommand;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.ReportSuccess;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.web.model.RelatedTileView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.ReportDetailView;
import de.paladinsinn.torg.dcis.web.model.ReportFormInput;
import de.paladinsinn.torg.dcis.web.model.ReportFormView;
import de.paladinsinn.torg.dcis.web.model.ReportListView;
import de.paladinsinn.torg.dcis.web.model.ReportRegistrationView;
import de.paladinsinn.torg.dcis.web.model.Option;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.View;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HANDLER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HOME;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.NOTE_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.ORGA;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.OWN_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.REPORT_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.FOREIGN_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.member;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.operative;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.report;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.tile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.notNull;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The report pages: reading, handing in, changing, and the team actions, with the checks of the controller. */
class ReportPagesControllerTest {
    private final MessageLocalizer t = ReportsWebFixtures.localizer();
    private final ReportQuery query = mock(ReportQuery.class);
    private final ReportCommand command = mock(ReportCommand.class);
    private final NoteToOperativesQuery noteQuery = mock(NoteToOperativesQuery.class);
    private final OperativeQuery operatives = mock(OperativeQuery.class);
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final ActivityQuery activities = mock(ActivityQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final Frame frame = ReportsWebFixtures.frame(t, true);
    private final Authentication authentication = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ExtendedModelMap model = new ExtendedModelMap();
    private ReportPagesController controller;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        var notes = new NoteViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.properties(),
                ReportsWebFixtures.history());
        var mapper = new ReportViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.properties(),
                ReportsWebFixtures.history(), notes, new TileViewMapper(t));
        controller = new ReportPagesController(query, command, noteQuery, operatives, new CommanderFilter(profiles),
                activities, callers, selection, views, mapper, ReportsWebFixtures.properties(), t,
                new ImageFields(mock(ImageCommand.class), t), notes);
        when(callers.from(authentication)).thenReturn(COMMANDER);
        when(selection.current(request)).thenReturn(HOME);
        when(views.frame(any(), any(), any())).thenReturn(frame);
        when(query.findByIdForRequest(eq(REPORT_ID), any(), anyBoolean(), any())).thenReturn(Optional.of(report()));
        when(query.participants(any(), any(), anyBoolean(), any())).thenReturn(List.of());
        when(query.noteOfReport(any(), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        when(operatives.findByOwner(ReportsWebFixtures.COMMANDER_ID)).thenReturn(List.of());
        when(noteQuery.selectableForReport(any(), any(), any())).thenReturn(List.of());
    }

    @Test
    void aManagerFiltersTheListByCommanderAndDay() {
        when(callers.from(authentication)).thenReturn(ORGA);
        when(query.search(eq(HOME), any(), any(), eq(ORGA))).thenReturn(new Page<>(List.of(report()), 1, 12, 30));
        // The commander is a user profile that the manager may see (ADR-056).
        UserProfile boss = UserProfile.builder().id(ReportsWebFixtures.COMMANDER_ID).name("Boss").build();
        when(profiles.get(ReportsWebFixtures.COMMANDER_ID, ORGA)).thenReturn(boss);
        when(profiles.list(any(), any(), eq(ORGA))).thenReturn(new Page<>(List.of(boss), 0, 100, 1));

        String view = controller.list(" " + ReportsWebFixtures.COMMANDER_ID + " ", "2026-12-01", "2026-12-02", true, 2,
                null, authentication, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/reportList");
        ArgumentCaptor<ReportFilter> filter = ArgumentCaptor.forClass(ReportFilter.class);
        ArgumentCaptor<PageRequest> page = ArgumentCaptor.forClass(PageRequest.class);
        verify(query).search(eq(HOME), filter.capture(), page.capture(), eq(ORGA));
        assertThat(filter.getValue().commander()).isEqualTo(ReportsWebFixtures.COMMANDER_ID);
        assertThat(filter.getValue().from()).isNotNull();
        assertThat(filter.getValue().includeDeleted()).isTrue();
        assertThat(page.getValue()).isEqualTo(new PageRequest(1, ReportViewMapper.PAGE_SIZE));
        assertThat(model.get("view")).isInstanceOf(ReportListView.class);
        assertThat(((ReportListView) model.get("view")).commanders()).containsExactly(
                new Option("", t.text("reports.filter.commander.all"), false),
                new Option(ReportsWebFixtures.COMMANDER_ID.toString(), "Boss", true));
        assertThat(response.getHeader("Vary")).isEqualTo("HX-Request");
    }

    @Test
    void aManagerWhoNamesAProfileThatIsHiddenOrUnknownGetsTheInvalidFilter() {
        when(callers.from(authentication)).thenReturn(ORGA);
        UUID hidden = UUID.fromString("90000000-0000-4000-8000-000000000002");
        when(profiles.get(hidden, ORGA)).thenThrow(new OperativeAccessDeniedException("orga", null));

        assertThatThrownBy(() -> controller.list(hidden.toString(), null, null, false, 1, null, authentication,
                request, response, model)).isInstanceOf(InvalidFilterException.class);
        verify(query, never()).search(any(), any(), any(), any());
    }

    @Test
    void aCommanderCanNotFilterByCommanderAndHtmxGetsTheFragment() {
        when(query.search(eq(HOME), any(), any(), eq(COMMANDER))).thenReturn(new Page<>(List.of(), 0, 12, 0));

        String view = controller.list(ReportsWebFixtures.COMMANDER_ID.toString(), null, null, false, 0, "true",
                authentication, request, response, model);

        assertThat(view).isEqualTo("dcis/fragments/reportResults");
        ArgumentCaptor<ReportFilter> filter = ArgumentCaptor.forClass(ReportFilter.class);
        verify(query).search(eq(HOME), filter.capture(), eq(new PageRequest(0, ReportViewMapper.PAGE_SIZE)),
                eq(COMMANDER));
        assertThat(filter.getValue().commander()).isNull();
        // A commander gets no options, and the submitted value is not even looked up.
        assertThat(((ReportListView) model.get("view")).commanders()).isEmpty();
        verifyNoInteractions(profiles);
    }

    @Test
    void theDetailPageShowsTheTeamTabOnRequestAndDefaultsToTheDetailsTab() {
        String view = controller.detail(REPORT_ID, null, "team", authentication, request, model);

        assertThat(view).isEqualTo("dcis/pages/reportDetail");
        assertThat(((ReportDetailView) model.get("view")).activeTab()).isEqualTo("team");
        controller.detail(REPORT_ID, null, "history", authentication, request, model);
        assertThat(((ReportDetailView) model.get("view")).activeTab()).isEqualTo("details");
        controller.detail(REPORT_ID, HOME, null, authentication, request, model);
        assertThat(((ReportDetailView) model.get("view")).activeTab()).isEqualTo("details");
    }

    @Test
    void theNarrowPageOffersTheConsentForTheRegistrationsThatWaitForTheOwner() {
        when(callers.from(authentication)).thenReturn(HANDLER);
        when(query.findByIdForRequest(eq(REPORT_ID), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        when(query.findForRegistration(REPORT_ID, null, HANDLER)).thenReturn(Optional.of(new RegistrationView(
                ActivityType.REPORT, REPORT_ID, "Raid", HOME, ReportsWebFixtures.NOW, null, null)));
        when(operatives.findByOwner(ReportsWebFixtures.HANDLER_ID)).thenReturn(List.of(operative(OWN_ID, "Own", false),
                operative(FOREIGN_ID, "Invited", false)));
        when(query.awaitingOwnerConsent(REPORT_ID, null, HANDLER)).thenReturn(java.util.Set.of(FOREIGN_ID));

        controller.detail(REPORT_ID, null, null, authentication, request, model);

        ReportRegistrationView page = (ReportRegistrationView) model.get("view");
        assertThat(page.awaiting()).extracting(ReportRegistrationView.Awaiting::label).containsExactly("Invited");
    }

    @Test
    void aReportTheCallerMayNotSeeLooksLikeAMissingOneUnlessTheCallerMayRegister() {
        when(query.findByIdForRequest(eq(REPORT_ID), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        when(query.findForRegistration(any(), any(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.detail(REPORT_ID, null, null, authentication, request, model))
                .isInstanceOf(ReportNotFoundException.class);
    }

    @Test
    void aHandlerWhoMayNotReadTheReportGetsTheNarrowRegistrationPage() {
        when(callers.from(authentication)).thenReturn(HANDLER);
        when(query.findByIdForRequest(eq(REPORT_ID), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        when(query.findForRegistration(REPORT_ID, null, HANDLER)).thenReturn(Optional.of(new RegistrationView(
                ActivityType.REPORT, REPORT_ID, "Raid", HOME, ReportsWebFixtures.NOW, null, null)));
        when(operatives.findByOwner(ReportsWebFixtures.HANDLER_ID)).thenReturn(List.of(operative(OWN_ID, "Own", false),
                operative(FOREIGN_ID, "Taken", false), operative(UUID.randomUUID(), "Gone", true)));
        when(query.mayRegister(null, REPORT_ID, OWN_ID, HANDLER)).thenReturn(true);

        String view = controller.detail(REPORT_ID, null, null, authentication, request, model);

        assertThat(view).isEqualTo("dcis/pages/reportRegistration");
        ReportRegistrationView page = (ReportRegistrationView) model.get("view");
        assertThat(page.registerable()).extracting(Option::label).containsExactly("Own");
        assertThat(page.other()).extracting(Option::label).containsExactly("Taken");
        assertThat(page.commander()).isNull();
        assertThat(page.commanderUrl()).isNull();
    }

    @Test
    void aDeletedReportIsReadWithItsTeamAndNoteForManagers() {
        when(callers.from(authentication)).thenReturn(ORGA);
        Report deleted = report().delete(java.time.Clock.fixed(ReportsWebFixtures.NOW.toInstant(),
                java.time.ZoneOffset.UTC));
        when(query.findByIdForRequest(eq(REPORT_ID), any(), eq(true), any())).thenReturn(Optional.of(deleted));
        when(operatives.findByOwner(ReportsWebFixtures.ORGA_ID)).thenReturn(List.of());

        controller.detail(REPORT_ID, null, null, authentication, request, model);

        verify(query).participants(REPORT_ID, HOME, true, ORGA);
        verify(query).noteOfReport(REPORT_ID, HOME, true, ORGA);
        assertThat(((ReportDetailView) model.get("view")).deleted()).isNotNull();
    }

    @Test
    void theCreateFormIsForCommandersAndManagersOnly() {
        assertThat(controller.newForm(authentication, request, model)).isEqualTo("dcis/pages/reportForm");
        assertThat(((ReportFormView) model.get("view")).create()).isTrue();

        when(callers.from(authentication)).thenReturn(HANDLER);
        assertThatThrownBy(() -> controller.newForm(authentication, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void theCreateFormNamesTheCommanderByTheNameOfTheProfile() {
        when(activities.commanderName(ReportsWebFixtures.COMMANDER_ID, COMMANDER))
                .thenReturn(Optional.of("Cora Commander"));

        controller.newForm(authentication, request, model);

        assertThat(((ReportFormView) model.get("view")).commander()).isEqualTo("Cora Commander");
    }

    @Test
    void theCreateFormFallsBackToTheLoginNameWithoutAProfileName() {
        // the profile has no name
        controller.newForm(authentication, request, model);
        assertThat(((ReportFormView) model.get("view")).commander()).isEqualTo("commander");

        // the caller has no profile at all: the use case is not asked
        OperativeCaller withoutProfile = new OperativeCaller("orga", java.util.Set.of("ORGA"));
        when(callers.from(authentication)).thenReturn(withoutProfile);
        controller.newForm(authentication, request, model);
        assertThat(((ReportFormView) model.get("view")).commander()).isEqualTo("orga");
        verify(activities, never()).commanderName(isNull(), any());
    }

    @Test
    void theNoteOptionsAreEmptyIfTheCallerMayNotReadNotes() {
        // The use case offers no note to a caller who may not read the notes of the faction.
        when(noteQuery.selectableForReport(any(), any(), any())).thenReturn(List.of());

        controller.newForm(authentication, request, model);

        assertThat(((ReportFormView) model.get("view")).notes()).hasSize(1);
    }

    @Test
    void handingInAReportRedirectsToTheNewReport() {
        when(command.create(any(), any(), eq(COMMANDER))).thenReturn(report());
        ReportFormInput input = new ReportFormInput("Raid", "tpi", NOTE_ID.toString(), "2026-12-01T10:30", "GOOD",
                "entry", null);

        String view = controller.create(HOME, input, authentication, request, response, model);

        assertThat(view).isEqualTo("redirect:/reports/" + REPORT_ID);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(
                org.springframework.http.HttpStatus.SEE_OTHER);
        ArgumentCaptor<Report> draft = ArgumentCaptor.forClass(Report.class);
        verify(command).create(draft.capture(), eq("entry"), eq(COMMANDER));
        // A new report belongs to the faction selected in the sidebar; a submitted faction is ignored (ADR-043).
        assertThat(draft.getValue().getFaction()).isEqualTo(HOME);
        assertThat(draft.getValue().getNote()).isEqualTo(NOTE_ID);
        assertThat(draft.getValue().getSuccess()).isEqualTo(ReportSuccess.GOOD);
        assertThat(draft.getValue().getName()).isEqualTo("Raid");
    }

    @Test
    void aFormShownForAnotherFactionIsRejected() {
        ReportFormInput input = new ReportFormInput("Raid", HOME, null, "2026-12-01T10:30", "GOOD", null, null);

        assertThatThrownBy(() -> controller.create("tpi", input, authentication, request, response, model))
                .isInstanceOf(RejectedFormException.class);
        assertThatThrownBy(() -> controller.create(null, input, authentication, request, response, model))
                .isInstanceOf(RejectedFormException.class);
        verify(command, never()).create(any(), any(), any());
    }

    @Test
    void invalidInputShowsTheFormAgainWithTheErrors() {
        ReportFormInput input = new ReportFormInput(" ", HOME, "not-a-uuid", "someday", "GOOD", null, " 7 ");

        String view = controller.create(HOME, input, authentication, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/reportForm");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(((ReportFormView) model.get("view")).errors()).hasSize(2);
        verify(command, never()).create(any(), any(), any());
    }

    @Test
    void theViolationsOfTheUseCaseAreTranslated() {
        when(command.create(any(), any(), any())).thenThrow(new InvalidReportException(
                List.of(Violation.of("name", Violation.REQUIRED))));
        ReportFormInput input = new ReportFormInput("", HOME, null, "2026-12-01T10:30", "GOOD", null, "x");

        controller.create(HOME, input, authentication, request, response, model);

        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(((ReportFormView) model.get("view")).errors()).containsExactly("Name is required.");
    }

    @Test
    void aConcurrentChangeAnswersWithConflict() {
        when(command.update(any(), any(), any(), any(), any())).thenThrow(new ConcurrentChangeException(
                de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType.REPORT, REPORT_ID, 1, 2));
        ReportFormInput input = new ReportFormInput("Raid", HOME, null, "2026-12-01T10:30", "GOOD", null, "1");

        controller.edit(REPORT_ID, null, input, authentication, request, response, model);

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(((ReportFormView) model.get("view")).errors()).hasSize(1);
    }

    @Test
    void editingUsesTheFactionOfTheStoredReportAndTheVersionOfTheForm() {
        when(command.update(any(), any(), any(), any(), any())).thenReturn(report());
        ReportFormInput input = new ReportFormInput("Raid", HOME, "", "2026-12-01T10:30", "FAILED", null, "2");

        String view = controller.edit(REPORT_ID, null, input, authentication, request, response, model);

        assertThat(view).isEqualTo("redirect:/reports/" + REPORT_ID);
        ArgumentCaptor<Report> changes = ArgumentCaptor.forClass(Report.class);
        verify(command).update(eq(HOME), eq(REPORT_ID), changes.capture(), isNull(), eq(COMMANDER));
        assertThat(changes.getValue().getVersion()).isEqualTo(2);
        assertThat(changes.getValue().getNote()).isNull();
    }

    @Test
    void theEditFormIsForTheCommanderOrAManagerOnly() {
        assertThat(controller.editForm(REPORT_ID, null, authentication, request, model))
                .isEqualTo("dcis/pages/reportForm");

        OperativeCaller other = new OperativeCaller("other", java.util.Set.of("COMMANDER"));
        when(callers.from(authentication)).thenReturn(other);
        assertThatThrownBy(() -> controller.editForm(REPORT_ID, null, authentication, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void deletingAndRestoringRedirect() {
        assertThat(controller.delete(REPORT_ID, null, authentication, request)).isEqualTo("redirect:/reports");
        verify(command).delete(HOME, REPORT_ID, COMMANDER);

        assertThat(controller.restore(REPORT_ID, null, authentication, request)).isEqualTo("redirect:/reports");
        verify(command).restore(null, REPORT_ID, COMMANDER);

        when(callers.from(authentication)).thenReturn(ORGA);
        assertThat(controller.restore(REPORT_ID, null, authentication, request))
                .isEqualTo("redirect:/reports/" + REPORT_ID);
    }

    @Test
    void everyTeamActionRunsTheCommandAndRedirectsToTheTeamTab() {
        UUID operative = OWN_ID;
        String back = "redirect:/reports/" + REPORT_ID + "?tab=team";

        assertThat(controller.register(REPORT_ID, null, operative, authentication, request, response, model))
                .isEqualTo(back);
        assertThat(controller.confirm(REPORT_ID, operative, null, true, authentication, request, response, model))
                .isEqualTo(back);
        assertThat(controller.decline(REPORT_ID, operative, null, authentication, request, response, model))
                .isEqualTo(back);
        assertThat(controller.unregister(REPORT_ID, operative, null, authentication, request, response, model))
                .isEqualTo(back);
        assertThat(controller.debrief(REPORT_ID, operative, null, "Well done", "GOOD", authentication, request,
                response, model)).isEqualTo(back);

        verify(command).register(null, REPORT_ID, operative, COMMANDER);
        verify(command).confirm(null, REPORT_ID, operative, true, COMMANDER);
        verify(command).decline(null, REPORT_ID, operative, COMMANDER);
        verify(command).unregister(null, REPORT_ID, operative, COMMANDER);
        verify(command).debrief(null, REPORT_ID, operative, "Well done", ReportSuccess.GOOD, COMMANDER);
    }

    @Test
    void debriefingNeedsAReportTheCallerMayReadButTheConsentOfTheOwnerDoesNot() {
        // Adapted with the approval of the user (2026-12-23): the owner confirms or declines on the narrow page.
        when(callers.from(authentication)).thenReturn(HANDLER);
        when(query.findByIdForRequest(eq(REPORT_ID), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThat(controller.confirm(REPORT_ID, OWN_ID, null, true, authentication, request, response, model))
                .isEqualTo("redirect:/reports/" + REPORT_ID + "?tab=team");
        assertThat(controller.decline(REPORT_ID, OWN_ID, null, authentication, request, response, model))
                .isEqualTo("redirect:/reports/" + REPORT_ID + "?tab=team");
        assertThatThrownBy(() -> controller.debrief(REPORT_ID, OWN_ID, null, "d", "GOOD", authentication, request,
                response, model)).isInstanceOf(ReportNotFoundException.class);
        verify(command).confirm(null, REPORT_ID, OWN_ID, true, HANDLER);
        verify(command).decline(null, REPORT_ID, OWN_ID, HANDLER);
        verify(command, never()).debrief(any(), any(), any(), any(), any(), any());
    }

    @Test
    void aHandlerRegistersAndUnregistersWithoutReadingTheReport() {
        when(callers.from(authentication)).thenReturn(HANDLER);
        when(query.findByIdForRequest(eq(REPORT_ID), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        controller.register(REPORT_ID, null, OWN_ID, authentication, request, response, model);
        controller.unregister(REPORT_ID, OWN_ID, null, authentication, request, response, model);

        verify(command).register(null, REPORT_ID, OWN_ID, HANDLER);
        verify(command).unregister(null, REPORT_ID, OWN_ID, HANDLER);
    }

    @Test
    void aRejectedRegistrationWithoutReadRightShowsTheNarrowPageWithTheErrors() {
        when(callers.from(authentication)).thenReturn(HANDLER);
        when(command.register(any(), any(), any(), any())).thenThrow(new InvalidReportException(
                List.of(Violation.of("operative", Violation.REQUIRED))));
        when(query.findByIdForRequest(eq(REPORT_ID), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        when(query.findForRegistration(any(), any(), any())).thenReturn(Optional.of(new RegistrationView(
                ActivityType.REPORT, REPORT_ID, "Raid", HOME, ReportsWebFixtures.NOW, null,
                new ProfileName(ReportsWebFixtures.COMMANDER_ID, "commander"))));
        when(operatives.findByOwner(ReportsWebFixtures.HANDLER_ID)).thenReturn(List.of());

        String view = controller.register(REPORT_ID, null, OWN_ID, authentication, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/reportRegistration");
        assertThat(response.getStatus()).isEqualTo(422);
        ReportRegistrationView page = (ReportRegistrationView) model.get("view");
        assertThat(page.errors()).containsExactly("Operative is required.");
        assertThat(page.commander()).isEqualTo("commander");
        assertThat(page.commanderUrl()).isEqualTo("/ctx/user-profile/" + ReportsWebFixtures.COMMANDER_ID + "?tab=briefings");
    }

    @Test
    void aRejectedTeamActionShowsTheTeamTabWithTheErrors() {
        when(command.confirm(any(), any(), any(), anyBoolean(), any())).thenThrow(new InvalidReportException(
                List.of(Violation.of("operative", Violation.REQUIRED))));
        when(query.findByIdForRequest(eq(REPORT_ID), any(), anyBoolean(), any())).thenReturn(Optional.of(report(
                member(OWN_ID, ParticipationStatus.TENTATIVE))));
        when(query.participants(any(), any(), anyBoolean(), any())).thenReturn(List.of(tile(OWN_ID, ParticipationStatus.TENTATIVE,
                false)));

        String view = controller.confirm(REPORT_ID, OWN_ID, null, false, authentication, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/reportDetail");
        assertThat(response.getStatus()).isEqualTo(422);
        ReportDetailView detail = (ReportDetailView) model.get("view");
        assertThat(detail.activeTab()).isEqualTo("team");
        assertThat(detail.errors()).containsExactly("Operative is required.");
    }

    @Test
    void theNoteOptionsAreTheNotesSelectableInTheFaction() {
        controller.newForm(authentication, request, model);

        verify(noteQuery).selectableForReport(eq(HOME), isNull(), eq(COMMANDER));
    }

    @Test
    void aMissingDateAndABlankVersionAreHandledLikeInvalidInput() {
        ReportFormInput input = new ReportFormInput("Raid", HOME, null, null, "GOOD", null, "");

        controller.edit(REPORT_ID, null, input, authentication, request, response, model);

        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(((ReportFormView) model.get("view")).errors()).hasSize(1);
    }

    // ---- related note tile ----

    @Test
    void theNoteTileFollowsTheChoiceOfTheFormAndStaysEmptyWithoutANote() {
        NoteToOperatives note = ReportsWebFixtures.note();
        when(noteQuery.findByIdForRequest(eq(note.getId()), isNull(), anyBoolean(), any()))
                .thenReturn(Optional.of(note));

        assertThat(controller.noteTile(note.getId().toString(), authentication, request, model))
                .isEqualTo("dcis/fragments/relatedTile");
        RelatedTileView related = (RelatedTileView) model.get(RelatedTileView.ATTRIBUTE);
        assertThat(related.note().name()).isEqualTo(note.getName());
        assertThat(related.mission()).isNull();

        controller.noteTile("", authentication, request, model);
        assertThat(((RelatedTileView) model.get(RelatedTileView.ATTRIBUTE)).empty()).isTrue();
    }

    @Test
    void aNewReportStartsWithoutANoteTile() {
        controller.newForm(authentication, request, model);

        assertThat(((RelatedTileView) model.get(RelatedTileView.ATTRIBUTE)).empty()).isTrue();
    }

    @Test
    void theNoteOptionsFollowTheDayAndKeepTheChosenNote() {
        UUID chosen = UUID.fromString("90000000-0000-4000-8000-0000000000e1");
        NoteToOperatives note = NoteToOperatives.builder().id(chosen).name("SYN Note").build();
        when(noteQuery.selectableForReport(eq("syn-other"), any(), eq(COMMANDER))).thenReturn(List.of(note));

        assertThat(controller.noteOptions("2026-12-24T10:00", chosen.toString(), "syn-other", authentication, request,
                model)).isEqualTo("dcis/fragments/selectOptions");
        @SuppressWarnings("unchecked")
        List<Option> options = (List<Option>) model.get("options");
        assertThat(options).extracting(Option::value, Option::selected)
                .containsExactly(tuple("", false), tuple(chosen.toString(), true));
        verify(noteQuery).selectableForReport(eq("syn-other"), notNull(), eq(COMMANDER));
    }

    @Test
    void withoutOrWithAMalformedDateTheNoteOptionsAreThoseOfTodayInTheSelectedFaction() {
        controller.noteOptions(null, null, null, authentication, request, model);
        controller.noteOptions("not a date", null, " ", authentication, request, model);
        controller.noteOptions(" ", null, null, authentication, request, model);

        verify(noteQuery, times(3)).selectableForReport(HOME, null, COMMANDER);
        @SuppressWarnings("unchecked")
        List<Option> options = (List<Option>) model.get("options");
        assertThat(options).singleElement().satisfies(option -> assertThat(option.selected()).isTrue());
    }
}
