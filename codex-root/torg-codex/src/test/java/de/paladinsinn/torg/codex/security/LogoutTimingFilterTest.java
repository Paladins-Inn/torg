/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link LogoutTimingFilter} records the {@code torg.codex.web.page} timer of {@code POST /logout} with the
 * exception tag of a failing logout and resolves the path relative to the servlet context path (ADR-023).
 */
class LogoutTimingFilterTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final LogoutTimingFilter filter = new LogoutTimingFilter(registry);

    @Test
    void failingLogoutIsTimedWithTheExceptionTagAndRethrown() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/logout");

        assertThatThrownBy(() -> filter.doFilter(request, new MockHttpServletResponse(), (r, s) -> {
            throw new ServletException("logout handler failed");
        })).isInstanceOf(ServletException.class).hasMessage("logout handler failed");

        Timer timer = registry.get(LogoutTimingFilter.PAGE_METER)
                .tag("page", "logout-submit")
                .tag("class", "LogoutFilter")
                .tag("method", "logout")
                .tag("exception", "ServletException")
                .timer();
        assertThat(timer.count()).isEqualTo(1L);
    }

    @Test
    void logoutBelowTheContextPathIsTimed() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/codex/logout");
        request.setContextPath("/codex");

        filter.doFilter(request, new MockHttpServletResponse(), (r, s) -> { });

        assertThat(successfulLogouts()).isEqualTo(1L);
    }

    @Test
    void pathOutsideTheContextPathIsComparedUnchanged() throws Exception {
        MockHttpServletRequest outside = new MockHttpServletRequest("POST", "/logout");
        outside.setContextPath("/codex");
        MockHttpServletRequest otherPage = new MockHttpServletRequest("POST", "/codex/spells");
        otherPage.setContextPath("/codex");

        filter.doFilter(outside, new MockHttpServletResponse(), (r, s) -> { });
        filter.doFilter(otherPage, new MockHttpServletResponse(), (r, s) -> { });

        assertThat(successfulLogouts()).isEqualTo(1L);
    }

    @Test
    void missingContextPathUsesTheRequestUri() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/logout") {
            @Override
            public String getContextPath() {
                return null;
            }
        };

        filter.doFilter(request, new MockHttpServletResponse(), (r, s) -> { });

        assertThat(successfulLogouts()).isEqualTo(1L);
    }

    private long successfulLogouts() {
        Timer timer = registry.find(LogoutTimingFilter.PAGE_METER).tag("exception", "none").timer();
        return timer == null ? 0L : timer.count();
    }
}
