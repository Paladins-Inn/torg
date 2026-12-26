/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.api.security.SharedProfileAuthorities;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The history fragment of an arbitration (ADR-053, ADR-060): the reader of the arbitration reads and adds entries; an
 * arbitration that the user may not see is unknown, and a rejected entry keeps status 200 for HTMX.
 */
class ArbitrationHistoryPagesControllerTest {
    private static final UUID ID = UUID.fromString("a4d00000-0000-4000-8000-000000000031");

    private final ArbitrationQuery arbitrations = mock(ArbitrationQuery.class);
    private final HistoryQuery query = mock(HistoryQuery.class);
    private final HistoryCommand command = mock(HistoryCommand.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final ArbitrationHistoryPagesController controller = new ArbitrationHistoryPagesController(arbitrations,
            query, command, new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf), views, TestLocalizer.create());
    private final TestingAuthenticationToken judge = new TestingAuthenticationToken("syn-judge", "n/a", "ROLE_JUDGE");

    private void found() {
        when(arbitrations.findById(eq(ID), anyBoolean(), any()))
                .thenReturn(Optional.of(Arbitration.builder().id(ID).build()));
        when(query.history(any(), any(), anyBoolean(), any(), any())).thenReturn(new Page<>(List.of(), 0, 10, 0));
        when(query.allowedTypes(any())).thenReturn(Set.of(HistoryType.PUBLIC));
    }

    @Test
    void theReaderOfTheArbitrationReadsItsHistory() {
        found();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/ctx");

        assertThat(controller.history(ID, "public", true, 2, judge, request, new ExtendedModelMap()))
                .isEqualTo("dcis/fragments/history");
        verify(query).history(eq(new HistoryOwner(de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType.ARBITRATION,
                ID, null)), eq(HistoryType.PUBLIC), eq(true), eq(PageSupport.pageRequest(2, 10)), any());
        verify(views).history(any(), eq("/ctx/arbitrations/" + ID + "/history"), any(), eq(HistoryType.PUBLIC),
                eq(true), any(), any(), eq(null), eq(List.of()));
    }

    @Test
    void anUnknownArbitrationHasNoHistory() {
        when(arbitrations.findById(eq(ID), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.history(ID, null, false, 1, judge, new MockHttpServletRequest(),
                new ExtendedModelMap())).isInstanceOf(ArbitrationNotFoundException.class);
    }

    @Test
    void anEntryIsAddedOrRejected() {
        found();
        MockHttpServletResponse page = new MockHttpServletResponse();
        MockHttpServletResponse htmx = new MockHttpServletResponse();

        assertThat(controller.add(ID, "public", "Note", "true", judge, new MockHttpServletRequest(),
                new MockHttpServletResponse(), new ExtendedModelMap())).isEqualTo("dcis/fragments/history");
        verify(command).add(any(), eq(HistoryType.PUBLIC), eq("Note"), any());
        doThrow(InvalidOperativeException.of(
                List.of(Violation.of("data", Violation.REQUIRED)))).when(command).add(any(), any(), any(), any());
        controller.add(ID, "public", " ", null, judge, new MockHttpServletRequest(), page, new ExtendedModelMap());
        controller.add(ID, "public", " ", "true", judge, new MockHttpServletRequest(), htmx, new ExtendedModelMap());

        assertThat(page.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        assertThat(htmx.getStatus()).isEqualTo(HttpStatus.OK.value());
        verify(views, org.mockito.Mockito.times(2)).history(any(), anyString(), any(), eq(null), eq(false), any(),
                any(), eq(" "), any());
    }
}
