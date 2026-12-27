/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.RequestCache;

import java.io.IOException;
import java.util.Objects;
import java.util.function.Function;

/**
 * The success handler of an OpenID Connect (OIDC) login (ADR-064): the browser returns to the saved request of the
 * session, which is the page of origin of the login link ({@link LoginReturnToFilter}) or the protected page that
 * needed the login. Without a saved request, the landing page of the application decides, for example its start
 * page.
 */
public class LandingPageSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {
    private final RequestCache cache;
    private final Function<Authentication, String> landing;

    /**
     * @param cache   the request cache of the web chain.
     * @param landing the landing page below the context path of a signed-in user without a saved request.
     */
    public LandingPageSuccessHandler(final RequestCache cache, final Function<Authentication, String> landing) {
        this.cache = Objects.requireNonNull(cache, "cache");
        setRequestCache(cache);
        this.landing = Objects.requireNonNull(landing, "landing");
    }

    /**
     * Redirects to the saved request or the landing page, and removes the saved request, so that it is used only once.
     *
     * @param request        the request of the callback of the login.
     * @param response       the response.
     * @param authentication the new authentication.
     * @throws ServletException if the redirect fails.
     * @throws IOException      if the redirect fails.
     */
    @Override
    public void onAuthenticationSuccess(final HttpServletRequest request, final HttpServletResponse response,
                                        final Authentication authentication) throws ServletException, IOException {
        super.onAuthenticationSuccess(request, response, authentication);
        cache.removeRequest(request, response);
    }

    @Override
    protected String determineTargetUrl(final HttpServletRequest request, final HttpServletResponse response,
                                        final Authentication authentication) {
        return landing.apply(authentication);
    }
}
