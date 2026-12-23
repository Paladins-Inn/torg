/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A failed OIDC login leads to the home page with the notification {@code login-failed}, and the log names only an
 * error code of the fixed list, never a free text of the request or of the identity provider.
 */
class LoginFailureHandlerTest {
    private final LoginFailureHandler handler = new LoginFailureHandler();

    private static MockHttpServletRequest callback() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/dcis/login/oauth2/code/sso");
        request.setContextPath("/dcis");
        return request;
    }

    private static OAuth2AuthenticationException failure(final String code) {
        return new OAuth2AuthenticationException(new OAuth2Error(code, "Description for user alice", null));
    }

    @Test
    void aCancelledLoginLeadsToTheHomePageWithTheNotification() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationFailure(callback(), response, failure("access_denied"));

        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo("/dcis/?notice=login-failed");
    }

    @Test
    void aFailureOfTheIdentityProviderLeadsToTheSameNotification() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationFailure(callback(), response, failure("invalid_token_response"));

        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo("/dcis/?notice=login-failed");
    }

    @Test
    void theReasonIsAKnownErrorCodeOrOther() {
        assertThat(LoginFailureHandler.reason(failure("access_denied"))).isEqualTo("access_denied");
        assertThat(LoginFailureHandler.reason(failure("authorization_request_not_found")))
                .isEqualTo("authorization_request_not_found");
        assertThat(LoginFailureHandler.reason(failure("invalid_token_response"))).isEqualTo("invalid_token_response");
        // the callback request chooses the error code: free text never reaches the log
        assertThat(LoginFailureHandler.reason(failure("alice\nforged log line"))).isEqualTo(LoginFailureHandler.OTHER);
        assertThat(LoginFailureHandler.reason(new BadCredentialsException("alice")))
                .isEqualTo(LoginFailureHandler.OTHER);
    }
}
