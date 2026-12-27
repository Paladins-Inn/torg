/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class LoginReturnToFilterTest {
    private static final LoginReturnTo PAGES = LoginReturnTo.excluding(List.of("/api"));
    private final LoginReturnToFilter filter = new LoginReturnToFilter(
            PathPatternRequestMatcher.pathPattern("/oauth2/authorization/*"), PAGES);

    @Test
    void theStartOfTheLoginSavesAValidPage() throws Exception {
        var request = new MockHttpServletRequest("GET", "/oauth2/authorization/sso");
        request.setParameter(LoginReturnTo.PARAMETER, "/missions?page=3");
        var chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        var saved = (SavedRequest) request.getSession().getAttribute(LoginReturnTo.SAVED_REQUEST_ATTRIBUTE);
        assertThat(saved.getRedirectUrl()).isEqualTo("/missions?page=3");
        assertThat(chain.getRequest()).isSameAs(request);
    }

    @Test
    void anExplicitPageReplacesTheSavedProtectedPage() throws Exception {
        var request = new MockHttpServletRequest("GET", "/oauth2/authorization/sso");
        request.getSession().setAttribute(LoginReturnTo.SAVED_REQUEST_ATTRIBUTE, "protected page");
        request.setParameter(LoginReturnTo.PARAMETER, "/missions");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        var saved = (SavedRequest) request.getSession().getAttribute(LoginReturnTo.SAVED_REQUEST_ATTRIBUTE);
        assertThat(saved.getRedirectUrl()).isEqualTo("/missions");
    }

    @Test
    void invalidOrMissingPagesAndOtherRequestsChangeNothing() throws Exception {
        var invalid = new MockHttpServletRequest("GET", "/oauth2/authorization/sso");
        invalid.setParameter(LoginReturnTo.PARAMETER, "https://evil.example");
        var missing = new MockHttpServletRequest("GET", "/oauth2/authorization/sso");
        var other = new MockHttpServletRequest("GET", "/missions");
        other.setParameter(LoginReturnTo.PARAMETER, "/missions");

        for (MockHttpServletRequest request : List.of(invalid, missing, other)) {
            var chain = new MockFilterChain();
            filter.doFilter(request, new MockHttpServletResponse(), chain);
            assertThat(request.getSession(false)).isNull();
            assertThat(chain.getRequest()).isSameAs(request);
        }
    }

    @Test
    void bothCollaboratorsAreRequired() {
        var start = PathPatternRequestMatcher.pathPattern("/x");
        assertThatNullPointerException().isThrownBy(() -> new LoginReturnToFilter(null, PAGES));
        assertThatNullPointerException().isThrownBy(() -> new LoginReturnToFilter(start, null));
    }
}
