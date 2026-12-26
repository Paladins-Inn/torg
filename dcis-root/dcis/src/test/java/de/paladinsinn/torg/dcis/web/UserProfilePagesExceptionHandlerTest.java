/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The error answers of the DCIS tabs of the user profiles (ADR-056): an unknown or hidden profile leads back with the
 * notification {@code not-found}; denied access gets 403 and a concurrent change 409, with an error page that leads
 * back to the list of the profiles.
 */
class UserProfilePagesExceptionHandlerTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-00000000a0ff");

    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final UserProfilePagesExceptionHandler handler = new UserProfilePagesExceptionHandler(callers, selection,
            views);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/user-profile/" + ID
            + "/operatives");
    private final ConcurrentModel model = new ConcurrentModel();
    private final Frame frame = new Frame(null, "/ctx", "f", null, List.of(), List.of(), false, false, null, null,
            "/user-profile", List.of());

    @BeforeEach
    void setUp() {
        OperativeCaller caller = OperativeCaller.anonymous();
        when(callers.from(auth)).thenReturn(caller);
        when(selection.current(request)).thenReturn("f");
        when(views.frame(request, caller, "f")).thenReturn(frame);
    }

    @Test
    void anUnknownOrHiddenProfileLeadsBackWithTheNotice() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(handler.notFound(new UserProfileNotFoundException(ID), auth, request, response, model)).isNull();
        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo("/?notice=not-found");
    }

    @Test
    void deniedAccessGets403AndAConcurrentChange409() {
        MockHttpServletResponse denied = new MockHttpServletResponse();
        assertThat(handler.forbidden(new OperativeAccessDeniedException("x", ID), auth, request, denied, model))
                .isEqualTo("dcis/pages/error");
        assertThat(denied.getStatus()).isEqualTo(403);
        assertThat(model.getAttribute("view")).isEqualTo(new ErrorView(frame, "error.forbidden.title",
                "userProfiles.error.forbidden", "/ctx/user-profile"));

        MockHttpServletResponse conflict = new MockHttpServletResponse();
        assertThat(handler.conflict(new ConcurrentChangeException(HistoryOwnerType.USER_PROFILE, ID, 1, 2), auth,
                request, conflict, model)).isEqualTo("dcis/pages/error");
        assertThat(conflict.getStatus()).isEqualTo(409);
        assertThat(((ErrorView) model.getAttribute("view")).title()).isEqualTo("userProfiles.error.conflict.title");
    }
}
