/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The history service rejects a manual entry with the exception of the operatives (ADR-053); the history fragments of
 * missions, briefings, and debriefs show its violations like every other rejection, instead of failing with 500.
 */
class DataObjectHistoryRejectedEntryTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000004");

    private final MissionQuery missions = mock(MissionQuery.class);
    private final HistoryQuery query = mock(HistoryQuery.class);
    private final HistoryCommand command = mock(HistoryCommand.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final MessageLocalizer t = TestLocalizer.create();
    private final DataObjectHistoryPagesController controller = new DataObjectHistoryPagesController(missions,
            mock(BriefingQuery.class), mock(DebriefQuery.class), query, command, callers, views, t);
    private final Authentication auth = mock(Authentication.class);
    private final OperativeCaller caller = new OperativeCaller("alice", Set.of("PLAYER"));
    private final Mission mission = Mission.builder().id(ID).factions(Set.of("f")).build();
    private final Violation violation = Violation.of("data", Violation.REQUIRED);

    private HistoryView prepare(final MockHttpServletRequest request) {
        when(callers.from(auth)).thenReturn(caller);
        when(query.allowedTypes(caller)).thenReturn(Set.of(HistoryType.PUBLIC));
        when(missions.findByIdForRequest(ID, "f", false, caller)).thenReturn(Optional.of(mission));
        when(command.add(HistoryOwner.of(mission), HistoryType.PUBLIC, "", caller))
                .thenThrow(InvalidOperativeException.of(List.of(violation)));
        Page<HistoryEntry> entries = new Page<>(List.of(), 0, OperativeHistoryPagesController.PAGE_SIZE, 0);
        when(query.history(HistoryOwner.of(mission), null, false,
                new PageRequest(0, OperativeHistoryPagesController.PAGE_SIZE), caller)).thenReturn(entries);
        HistoryView history = mock(HistoryView.class);
        when(views.history(request, "/missions/" + ID + "/history", caller, null, false, entries,
                Set.of(HistoryType.PUBLIC), "", List.of(new HistoryForm.Error(HistoryForm.TEXT_INPUT,
                        ViolationMessages.message(violation, t))))).thenReturn(history);
        return history;
    }

    @Test
    void aRejectedEntryOfTheOperativesExceptionGets422WithoutHtmx() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        ConcurrentModel model = new ConcurrentModel();
        HistoryView history = prepare(request);

        String view = controller.addToMission(ID, "f", "public", "", null, auth, request, response, model);

        assertThat(view).isEqualTo("torg/history/history");
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(model.getAttribute("view")).isSameAs(history);
    }

    @Test
    void aRejectedEntryOfTheOperativesExceptionKeepsStatus200ForHtmx() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        ConcurrentModel model = new ConcurrentModel();
        HistoryView history = prepare(request);

        controller.addToMission(ID, "f", "public", "", "true", auth, request, response, model);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(model.getAttribute("view")).isSameAs(history);
    }
}
