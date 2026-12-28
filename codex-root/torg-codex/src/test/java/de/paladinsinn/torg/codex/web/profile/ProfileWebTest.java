/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.profile;

import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;


import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The reader layout of the profile pages of the Torg Codex (ADR-064). */
class ProfileWebTest {
    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    private static void request() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    @Test
    void theProfilePagesUseTheNavigationOfTheReaderLayout() {
        NavContextViewModel fallback = ProfileLayout.nav();
        assertThat(fallback.signedIn()).isFalse();

        request();
        assertThat(ProfileLayout.nav().activeArea()).isNull();

        CodexViewMapper mapper = mock(CodexViewMapper.class);
        NavContextViewModel nav = NavContextViewModel.create(null, true);
        when(mapper.toNavContext(isNull(), any())).thenReturn(nav);
        var context = new GenericWebApplicationContext();
        context.registerBean(CodexViewMapper.class, () -> mapper);
        context.refresh();
        var withContext = new MockHttpServletRequest();
        withContext.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(withContext));
        assertThat(ProfileLayout.nav()).isSameAs(nav);

        var empty = new GenericWebApplicationContext();
        empty.refresh();
        withContext.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, empty);
        assertThat(ProfileLayout.nav().signedIn()).isFalse();
    }
}
