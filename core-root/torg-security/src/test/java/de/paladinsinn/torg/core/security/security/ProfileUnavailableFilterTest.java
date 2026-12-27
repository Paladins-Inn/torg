/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationServiceException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** An unavailable user profile of a bearer token is a temporary failure and no refusal (ADR-064). */
class ProfileUnavailableFilterTest {
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void anUnavailableProfileAnswers503WithTheTimeOfTheNextTry() throws Exception {
        new ProfileUnavailableFilter().doFilter(new MockHttpServletRequest(), response, (request, answer) -> {
            throw new ProfileUnavailableException();
        });

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getHeader("Retry-After")).isEqualTo("60");
        assertThat(response.getContentAsString()).isEmpty();
    }

    @Test
    void theApplicationWritesItsOwnAnswer() throws Exception {
        new ProfileUnavailableFilter((request, answer, failure) -> {
            answer.setStatus(503);
            answer.getWriter().write("syn");
        }).doFilter(new MockHttpServletRequest(), response, (request, answer) -> {
            throw new ProfileUnavailableException();
        });

        assertThat(response.getContentAsString()).isEqualTo("syn");
        assertThatNullPointerException().isThrownBy(() -> new ProfileUnavailableFilter(null));
    }

    @Test
    void everythingElsePasses() throws Exception {
        ProfileUnavailableFilter filter = new ProfileUnavailableFilter();
        filter.doFilter(new MockHttpServletRequest(), response, (request, answer) -> { });
        assertThat(response.getStatus()).isEqualTo(200);

        assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest(), response, (request, answer) -> {
            throw new AuthenticationServiceException("syn");
        })).isInstanceOf(AuthenticationServiceException.class);
    }
}
