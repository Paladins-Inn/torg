/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.COMMANDER_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.NOTE_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.ORGA;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.REPORT_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.note;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.report;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The history fragments of the reports and notes (ADR-053). */
class ReportsHistoryPagesControllerTest {
    private final MessageLocalizer t = ReportsWebFixtures.localizer();
    private final ReportQuery reports = mock(ReportQuery.class);
    private final NoteToOperativesQuery notes = mock(NoteToOperativesQuery.class);
    private final HistoryQuery query = mock(HistoryQuery.class);
    private final HistoryCommand command = mock(HistoryCommand.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final Authentication authentication = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ExtendedModelMap model = new ExtendedModelMap();
    private ReportsHistoryPagesController controller;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        request.setContextPath("/ctx");
        controller = new ReportsHistoryPagesController(reports, notes, query, command, callers, views, t);
        when(callers.from(authentication)).thenReturn(ORGA);
        when(reports.findByIdForRequest(eq(REPORT_ID), any(), anyBoolean(), any())).thenReturn(Optional.of(report()));
        when(notes.findByIdForRequest(eq(NOTE_ID), any(), anyBoolean(), any())).thenReturn(Optional.of(note()));
        when(query.history(any(), any(), anyBoolean(), any(), any())).thenReturn(new Page<>(List.of(), 0, 10, 0));
        when(query.allowedTypes(any())).thenReturn(Set.of(HistoryType.PUBLIC));
    }

    @Test
    void theReportHistoryIsLoadedForTheOwnerOfTheReport() {
        assertThat(controller.reportHistory(REPORT_ID, null, "public", false, 1, authentication, request, model))
                .isEqualTo("torg/history/history");

        verify(query).history(eq(new HistoryOwner(HistoryOwnerType.REPORT, REPORT_ID, COMMANDER_ID)),
                eq(HistoryType.PUBLIC), eq(false), any(), eq(ORGA));
        verify(views).history(request, "/ctx/reports/" + REPORT_ID + "/history", ORGA, HistoryType.PUBLIC, false,
                new Page<>(List.of(), 0, 10, 0), Set.of(HistoryType.PUBLIC), null, List.of());
    }

    @Test
    void theNoteHistoryIsLoadedForTheOwnerOfTheNote() {
        controller.noteHistory(NOTE_ID, null, null, true, 0, authentication, request, model);

        verify(query).history(eq(new HistoryOwner(HistoryOwnerType.NOTE_TO_OPERATIVE, NOTE_ID, null)), eq(null),
                eq(true), any(), eq(ORGA));
    }

    @Test
    void anEntryIsAddedAndTheFragmentIsRefreshed() {
        controller.addToReport(REPORT_ID, null, "public", "Met the contact", null, authentication, request, response,
                model);
        controller.addToNote(NOTE_ID, null, "public", "Checked", null, authentication, request, response, model);

        verify(command).add(new HistoryOwner(HistoryOwnerType.REPORT, REPORT_ID, COMMANDER_ID), HistoryType.PUBLIC,
                "Met the contact", ORGA);
        verify(command).add(new HistoryOwner(HistoryOwnerType.NOTE_TO_OPERATIVE, NOTE_ID, null), HistoryType.PUBLIC,
                "Checked", ORGA);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void aRejectedEntryShowsTheErrorsAndHtmxKeepsStatusOk() {
        when(command.add(any(), any(), any(), any())).thenThrow(InvalidOperativeException.of(
                List.of(Violation.of("data", Violation.REQUIRED))));

        controller.addToReport(REPORT_ID, null, "public", "", null, authentication, request, response, model);
        assertThat(response.getStatus()).isEqualTo(422);

        MockHttpServletResponse htmx = new MockHttpServletResponse();
        controller.addToNote(NOTE_ID, null, "public", "", "true", authentication, request, htmx, model);
        assertThat(htmx.getStatus()).isEqualTo(200);
        verify(views, org.mockito.Mockito.times(2)).history(eq(request), any(String.class), any(), any(), anyBoolean(), any(), any(), eq(""),
                eq(List.of(new HistoryForm.Error(HistoryForm.TEXT_INPUT, "Data is required."))));
    }

    @Test
    void aReportOrNoteTheCallerMayNotSeeHasNoHistory() {
        when(reports.findByIdForRequest(any(), any(), anyBoolean(), any())).thenReturn(Optional.empty());
        when(notes.findByIdForRequest(any(), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.reportHistory(REPORT_ID, null, null, false, 1, authentication, request,
                model)).isInstanceOf(ReportNotFoundException.class);
        assertThatThrownBy(() -> controller.noteHistory(NOTE_ID, null, null, false, 1, authentication, request,
                model)).isInstanceOf(NoteToOperativesNotFoundException.class);
    }
}
