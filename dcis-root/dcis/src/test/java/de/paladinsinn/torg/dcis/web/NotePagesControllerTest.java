/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidNoteToOperativesException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesCommand;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesShown;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.NoteDetailView;
import de.paladinsinn.torg.dcis.web.model.NoteFormInput;
import de.paladinsinn.torg.dcis.web.model.NoteFormView;
import de.paladinsinn.torg.dcis.web.model.NoteListView;
import de.paladinsinn.torg.dcis.web.model.NoteReportsView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;

import java.time.Period;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HANDLER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HOME;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.NOTE_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.ORGA;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.OTHER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.note;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.report;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The pages of the notes to operatives: reading, the Reports tab, changing, and the checks of the controller. */
class NotePagesControllerTest {
    private final MessageLocalizer t = ReportsWebFixtures.localizer();
    private final NoteToOperativesQuery query = mock(NoteToOperativesQuery.class);
    private final NoteToOperativesCommand command = mock(NoteToOperativesCommand.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final Frame frame = ReportsWebFixtures.frame(t, true);
    private final Authentication authentication = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ExtendedModelMap model = new ExtendedModelMap();
    private NotePagesController controller;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        request.setContextPath("/ctx");
        var notes = new NoteViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.properties(),
                ReportsWebFixtures.history());
        var reports = new ReportViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.properties(),
                ReportsWebFixtures.history(), notes, new TileViewMapper(t), mock(TileImageQuery.class));
        controller = new NotePagesController(query, command, callers, selection, views, notes, reports,
                t, new ImageFields(mock(ImageCommand.class), t));
        when(callers.from(authentication)).thenReturn(ORGA);
        when(selection.current(request)).thenReturn(HOME);
        when(views.frame(any(), any(), any())).thenReturn(frame);
        when(query.findByIdForRequest(eq(NOTE_ID), any(), anyBoolean(), any())).thenReturn(Optional.of(note()));
        when(query.newNote(HOME)).thenReturn(note().toBuilder().id(null).version(null).build());
    }

    private static NoteFormInput input(final String period, final String publish, final List<String> factions) {
        return new NoteFormInput("Rumour", factions, "Heard", "Secret", publish, "2026-12-01", period,
                "entry", null);
    }

    @Test
    void theListSearchesTheFactionOfTheSession() {
        when(query.search(eq(HOME), any(), any(), eq(ORGA))).thenReturn(new Page<>(List.of(note()), 0, 12, 1));

        String view = controller.list(" rumour ", true, 0, null, authentication, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/noteList");
        verify(query).search(HOME, new NoteToOperativesFilter(" rumour ", true),
                new PageRequest(0, NoteViewMapper.PAGE_SIZE), ORGA);
        assertThat(model.get("view")).isInstanceOf(NoteListView.class);
        assertThat(response.getHeader("Vary")).isEqualTo("HX-Request");
    }

    @Test
    void htmxGetsTheFragmentAndABlankSearchIsNoFilter() {
        when(query.search(any(), any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 12, 0));

        assertThat(controller.list(" ", false, 1, "true", authentication, request, response, model))
                .isEqualTo("dcis/fragments/noteResults");
        verify(query).search(HOME, NoteToOperativesFilter.all(), new PageRequest(0, NoteViewMapper.PAGE_SIZE), ORGA);
    }

    @Test
    void theDetailPageShowsTheNote() {
        assertThat(controller.detail(NOTE_ID, null, authentication, request, model)).isEqualTo("dcis/pages/noteDetail");
        assertThat(((NoteDetailView) model.get("view")).internalNote()).isEqualTo("Secret plan");
    }

    @Test
    void aNoteTheCallerMayNotSeeLooksLikeAMissingOne() {
        when(query.findByIdForRequest(eq(NOTE_ID), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.detail(NOTE_ID, null, authentication, request, model))
                .isInstanceOf(NoteToOperativesNotFoundException.class);
        assertThatThrownBy(() -> controller.reports(NOTE_ID, null, false, 1, authentication, request, model))
                .isInstanceOf(NoteToOperativesNotFoundException.class);
    }

    @Test
    void theReportsTabListsAllLinkedReportsAsTiles() {
        when(query.reportsOfNote(eq(NOTE_ID), any(), anyBoolean(), any(), any()))
                .thenReturn(new Page<>(List.of(report()), 0, 12, 1));

        String view = controller.reports(NOTE_ID, null, true, 1, authentication, request, model);

        assertThat(view).isEqualTo("dcis/fragments/noteReports");
        NoteReportsView tab = (NoteReportsView) model.get("view");
        assertThat(tab.tiles()).hasSize(1);
        assertThat(tab.url()).isEqualTo("/ctx/notes-to-operatives/" + NOTE_ID + "/reports");
        verify(query).reportsOfNote(NOTE_ID, null, true, new PageRequest(0, NoteViewMapper.PAGE_SIZE), ORGA);
        controller.reports(NOTE_ID, null, false, 1, authentication, request, model);
        verify(query).reportsOfNote(NOTE_ID, null, false, new PageRequest(0, NoteViewMapper.PAGE_SIZE), ORGA);
    }

    @Test
    void theCreateFormIsForTheOrgaAndAdminsOnly() {
        assertThat(controller.newForm(authentication, request, model)).isEqualTo("dcis/pages/noteForm");
        assertThat(((NoteFormView) model.get("view")).create()).isTrue();

        when(callers.from(authentication)).thenReturn(HANDLER);
        assertThatThrownBy(() -> controller.newForm(authentication, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> controller.editForm(NOTE_ID, null, authentication, request, model))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void theEditFormShowsTheStoredNote() {
        assertThat(controller.editForm(NOTE_ID, null, authentication, request, model)).isEqualTo("dcis/pages/noteForm");
        assertThat(((NoteFormView) model.get("view")).create()).isFalse();
    }

    @Test
    void creatingANoteReadsTheInputAndRedirects() {
        when(command.create(any(), any(), eq(ORGA))).thenReturn(note());

        String view = controller.create(input("P2W", "2026-12-01", List.of(HOME, OTHER)), authentication,
                request, response, model);

        assertThat(view).isEqualTo("redirect:/notes-to-operatives/" + NOTE_ID);
        ArgumentCaptor<NoteToOperatives> draft = ArgumentCaptor.forClass(NoteToOperatives.class);
        verify(command).create(draft.capture(), eq("entry"), eq(ORGA));
        assertThat(draft.getValue().getPeriod()).isEqualTo(Period.ofWeeks(2));
        assertThat(draft.getValue().getFactions()).containsExactlyInAnyOrder(HOME, OTHER);
        assertThat(draft.getValue().getInternalNote()).isEqualTo("Secret");
    }

    @Test
    void noFactionsAreHandedOnForTheUseCaseToJudge() {
        when(command.create(any(), any(), any())).thenReturn(note());
        NoteFormInput noFactions = new NoteFormInput("N", null, " ", " ", "2026-12-01", "2026-12-01",
                "P1M", null, null);

        controller.create(noFactions, authentication, request, response, model);

        ArgumentCaptor<NoteToOperatives> draft = ArgumentCaptor.forClass(NoteToOperatives.class);
        verify(command).create(draft.capture(), isNull(), eq(ORGA));
        assertThat(draft.getValue().getFactions()).isEmpty();
        assertThat(draft.getValue().getDescription()).isNull();
    }

    @Test
    void invalidDatesAndPeriodsShowTheFormAgain() {
        String view = controller.create(input("one month", "tomorrow", List.of(HOME)), authentication, request,
                response, model);

        assertThat(view).isEqualTo("dcis/pages/noteForm");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(((NoteFormView) model.get("view")).errors()).hasSize(2);
        NoteFormInput missing = new NoteFormInput("N", List.of(HOME), "d", null, null, null, null, null, null);
        controller.create(missing, authentication, request, response, model);
        assertThat(((NoteFormView) model.get("view")).errors()).hasSize(3);
        verify(command, never()).create(any(), any(), any());
    }

    @Test
    void theViolationsOfTheUseCaseAreTranslated() {
        when(command.create(any(), any(), any())).thenThrow(new InvalidNoteToOperativesException(
                List.of(Violation.of("name", Violation.REQUIRED))));

        controller.create(input("P1M", "2026-12-01", List.of(HOME)), authentication, request, response, model);

        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(((NoteFormView) model.get("view")).errors()).containsExactly("Name is required.");
    }

    @Test
    void aConcurrentChangeAnswersWithConflict() {
        when(command.update(any(), any(), any(), any(), any(), any())).thenThrow(new ConcurrentChangeException(
                HistoryOwnerType.NOTE_TO_OPERATIVE, NOTE_ID));

        controller.edit(NOTE_ID, null, input("P1M", "2026-12-01", List.of(HOME)), authentication, request,
                response, model);

        assertThat(response.getStatus()).isEqualTo(409);
    }

    @Test
    void editingRunsTheUpdateAndRedirects() {
        when(command.update(any(), any(), any(), any(), any(), any())).thenReturn(note());

        String view = controller.edit(NOTE_ID, HOME, input("P1M", "2026-12-01", List.of(HOME)),
                authentication, request, response, model);

        assertThat(view).isEqualTo("redirect:/notes-to-operatives/" + NOTE_ID);
        verify(command).update(eq(HOME), eq(NOTE_ID), any(), eq(new NoteToOperativesShown(null, Set.of())), eq("entry"),
                eq(ORGA));
        for (String shown : List.of("2026-01-01T00:00:00Z", "no date")) {
            controller.edit(NOTE_ID, HOME, new NoteFormInput("N", List.of(HOME), "d", null, "2026-12-01", "2026-12-01",
                    "P1M", "entry", shown, List.of(OTHER), null, null, null, null), authentication, request, response,
                    model);
        }
        verify(command).update(eq(HOME), eq(NOTE_ID), any(), eq(new NoteToOperativesShown(
                java.time.OffsetDateTime.parse("2026-01-01T00:00:00Z"), Set.of(OTHER))), eq("entry"), eq(ORGA));
        verify(command).update(eq(HOME), eq(NOTE_ID), any(), eq(new NoteToOperativesShown(null, Set.of(OTHER))),
                eq("entry"), eq(ORGA));
    }

    @Test
    void assigningDeletingAndRestoringRedirect() {
        assertThat(controller.assign(NOTE_ID, null, List.of(OTHER), authentication, request, response, model))
                .isEqualTo("redirect:/notes-to-operatives/" + NOTE_ID);
        verify(command).assignFactions(null, NOTE_ID, Set.of(OTHER), ORGA);
        controller.assign(NOTE_ID, null, null, authentication, request, response, model);
        verify(command).assignFactions(null, NOTE_ID, Set.of(), ORGA);

        assertThat(controller.delete(NOTE_ID, null, authentication, request)).isEqualTo("redirect:/notes-to-operatives");
        verify(command).delete(null, NOTE_ID, ORGA);
        assertThat(controller.restore(NOTE_ID, null, authentication, request))
                .isEqualTo("redirect:/notes-to-operatives/" + NOTE_ID);
        verify(command).restore(null, NOTE_ID, ORGA);
    }

    @Test
    void anInvalidAssignmentShowsTheDetailPageWithTheErrors() {
        when(command.assignFactions(any(), any(), any(), any())).thenThrow(new InvalidNoteToOperativesException(
                List.of(Violation.of("factions", Violation.UNKNOWN_FACTION))));

        String view = controller.assign(NOTE_ID, null, List.of("nowhere"), authentication, request, response, model);

        assertThat(view).isEqualTo("dcis/pages/noteDetail");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(((NoteDetailView) model.get("view")).errors()).hasSize(1);
    }
}
