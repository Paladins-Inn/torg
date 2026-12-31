/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.HandlerEntry;
import de.paladinsinn.torg.dcis.application.port.in.InvalidBriefingException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.BriefingHandlerBlocksView;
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

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link BriefingHandlerBlockPagesController}: the page of the handler blocks of a briefing (ADR-056), the
 * redirects after a change, and the errors of a refused change. All ports are mocks.
 */
class BriefingHandlerBlockPagesControllerTest {
    private static final UUID ALICE = UUID.fromString("90000000-0000-4000-8000-000000000003");
    private static final UUID HANDLER = UUID.fromString("90000000-0000-4000-8000-000000000004");
    private static final String FACTION = "delphi-council";

    private final BriefingQuery briefings = mock(BriefingQuery.class);
    private final BriefingHandlerBlockQuery query = mock(BriefingHandlerBlockQuery.class);
    private final BriefingHandlerBlockCommand command = mock(BriefingHandlerBlockCommand.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final BriefingViewMapper mapper = mock(BriefingViewMapper.class);
    private final Authentication authentication = mock(Authentication.class);
    private final OperativeCaller commander = new OperativeCaller("alice", Set.of("COMMANDER"), ALICE);
    private final Frame frame = mock(Frame.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final UUID briefingId = UUID.randomUUID();
    private final BriefingHandlerBlocksView view = mock(BriefingHandlerBlocksView.class);
    private final List<HandlerEntry> blocked = List.of(new HandlerEntry(HANDLER, "SYN Handler", List.of()));
    private BriefingHandlerBlockPagesController controller;

    @BeforeEach
    void setUp() {
        controller = new BriefingHandlerBlockPagesController(briefings, query, command, callers, views, mapper,
                TestLocalizer.create());
        when(callers.from(authentication)).thenReturn(commander);
        when(views.frame(any(), any(), any())).thenReturn(frame);
        when(briefings.findByIdForRequest(eq(briefingId), any(), anyBoolean(), any())).thenReturn(Optional.of(
                Briefing.builder().id(briefingId).faction(FACTION).commander(ALICE).build()));
        when(query.blockedHandlers(any(), eq(briefingId), any())).thenReturn(blocked);
        when(query.blockableHandlers(any(), eq(briefingId), any())).thenReturn(List.of());
        when(mapper.handlerBlocks(any(), any(), any(), any(), any())).thenReturn(view);
    }

    @Test
    void thePageShowsTheBlockedAndTheBlockableHandlers() {
        String name = controller.page(briefingId, null, authentication, request, model);

        assertThat(name).isEqualTo("dcis/pages/briefingHandlerBlocks");
        assertThat(model.getAttribute("view")).isSameAs(view);
        verify(views).frame(request, commander, FACTION);
        verify(mapper).handlerBlocks(frame, briefingId, blocked, List.of(), List.of());
    }

    @Test
    void aBriefingTheCallerMayNotSeeLooksLikeAMissingOne() {
        UUID unknown = UUID.randomUUID();
        when(briefings.findByIdForRequest(eq(unknown), any(), anyBoolean(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.page(unknown, FACTION, authentication, request, model))
                .isInstanceOf(BriefingNotFoundException.class);
    }

    @Test
    void blockingAndUnblockingLeadBackToThePage() {
        String blockedName = controller.block(briefingId, FACTION, " " + HANDLER + " ", authentication, request,
                response, model);
        String unblockedName = controller.unblock(briefingId, null, HANDLER.toString(), authentication, request,
                response, model);

        assertThat(blockedName).isEqualTo("redirect:/briefings/" + briefingId + "/blocked-handlers");
        assertThat(unblockedName).isEqualTo(blockedName);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
        verify(command).block(FACTION, briefingId, HANDLER, commander);
        verify(command).unblock(null, briefingId, HANDLER, commander);
    }

    @Test
    void aRefusedBlockShowsThePageWithTheError() {
        when(command.block(any(), any(), any(), any())).thenThrow(new InvalidBriefingException(
                List.of(Violation.of("handler", Violation.HANDLER_IS_COMMANDER))));

        String name = controller.block(briefingId, null, HANDLER.toString(), authentication, request, response, model);

        assertThat(name).isEqualTo("dcis/pages/briefingHandlerBlocks");
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).handlerBlocks(eq(frame), eq(briefingId), any(), any(), errors.capture());
        assertThat(errors.getValue()).singleElement().asString().isNotBlank();
    }

    @Test
    void aMalformedOrMissingHandlerIsAnUnknownOne() {
        controller.unblock(briefingId, null, "not-a-uuid", authentication, request, response, model);
        controller.block(briefingId, null, null, authentication, request, response, model);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
        verify(command, never()).block(any(), any(), any(), any());
        verify(command, never()).unblock(any(), any(), any(), any());
    }
}
