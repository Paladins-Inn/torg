/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.profile;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Only the own account ends the session (ADR-064, ADR-065).
 */
class OwnAccountClosedInterceptorTest {
    private static final UUID OWN = new UUID(0, 1);

    private final LogoutSuccessHandler signedOut = mock(LogoutSuccessHandler.class);
    private final OwnAccountClosedInterceptor interceptor = new OwnAccountClosedInterceptor(signedOut);
    private final ModelAndView view = new ModelAndView("redirect:/user-profile/" + OWN);

    private MockHttpServletRequest closing(final UUID profile) {
        return new MockHttpServletRequest("POST", "/user-profile/" + profile + "/close");
    }

    @Test
    void theOwnAccountEndsTheSession() throws Exception {
        MockHttpServletRequest request = closing(OWN);
        request.getSession();
        request.setUserPrincipal(new TestingAuthenticationToken("syn", null, List.of(new UserProfileAuthority(OWN))));

        interceptor.postHandle(request, new MockHttpServletResponse(), this, view);

        assertThat(request.getSession(false)).isNull();
        assertThat(view.wasCleared()).isTrue();
        verify(signedOut).onLogoutSuccess(any(), any(), any());
    }

    @Test
    void theAccountOfSomebodyElseAndARequestWithoutAUserEndNoSession() throws Exception {
        MockHttpServletRequest foreign = closing(new UUID(0, 2));
        foreign.setUserPrincipal(new TestingAuthenticationToken("syn", null, List.of(new UserProfileAuthority(OWN))));

        interceptor.postHandle(foreign, new MockHttpServletResponse(), this, view);
        interceptor.postHandle(closing(OWN), new MockHttpServletResponse(), this, view);

        assertThat(view.wasCleared()).isFalse();
        verifyNoInteractions(signedOut);
    }
}
