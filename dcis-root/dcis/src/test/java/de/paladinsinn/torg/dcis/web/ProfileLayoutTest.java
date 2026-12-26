/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.DispatcherServlet;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The DCIS layout of the shared profile pages (ADR-064): the frame of the current request from the beans of the web
 * application, and no frame outside a request.
 */
class ProfileLayoutTest {
    @AfterEach
    void reset() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    void theFrameComesFromTheSignedInUserAndTheFactionOfTheSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        WebApplicationContext context = mock(WebApplicationContext.class);
        OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
        FactionSelection selection = mock(FactionSelection.class);
        DcisViewMapper views = mock(DcisViewMapper.class);
        TestingAuthenticationToken authentication = new TestingAuthenticationToken("alice", null, "ROLE_HANDLER");
        OperativeCaller caller = new OperativeCaller("alice", Set.of("HANDLER"));
        Frame frame = new Frame(null, "", "f", null, List.of(), List.of(), true, false, "alice", null, "/", List.of());
        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        when(context.getBean(OperativeCallerFactory.class)).thenReturn(callers);
        when(context.getBean(FactionSelection.class)).thenReturn(selection);
        when(context.getBean(DcisViewMapper.class)).thenReturn(views);
        when(callers.from(authentication)).thenReturn(caller);
        when(selection.current(request)).thenReturn("f");
        when(views.frame(request, caller, "f")).thenReturn(frame);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(ProfileLayout.frame()).isSameAs(frame);
    }

    @Test
    void thereIsNoFrameOutsideARequest() {
        assertThatThrownBy(ProfileLayout::frame).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void thereIsNoFrameWithoutTheWebApplication() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));

        assertThatThrownBy(ProfileLayout::frame).isInstanceOf(IllegalStateException.class);
    }
}
