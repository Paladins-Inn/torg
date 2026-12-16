/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.ConfigurableMockMvcBuilder;

/**
 * Makes MockMvc requests that carry a session look like a browser presenting its session cookie.
 *
 * <p>Since Spring Framework 7.0.10 {@code MockHttpServletRequest#isRequestedSessionIdValid()} is only true when a
 * requested session ID is set. Without it Spring Security's session-fixation protection skips the ID rotation on
 * login, so tests asserting the rotation would no longer reflect what a real servlet container does.
 */
public final class BrowserSessionCookie {

    private BrowserSessionCookie() {
    }

    /**
     * Applies the session cookie behaviour to every request of a MockMvc builder.
     *
     * @param builder the MockMvc builder
     * @param <B> the builder type
     * @return the same builder
     */
    public static <B extends ConfigurableMockMvcBuilder<B>> B presentSessionCookie(B builder) {
        return builder.defaultRequest(MockMvcRequestBuilders.get("/").with(requestedSessionId()));
    }

    /**
     * Sets the requested session ID to the ID of the session attached to the request, if any.
     *
     * @return the post-processor
     */
    public static RequestPostProcessor requestedSessionId() {
        return request -> {
            var session = request.getSession(false);
            if (session != null) {
                request.setRequestedSessionId(session.getId());
            }
            return request;
        };
    }
}
