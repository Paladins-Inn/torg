/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.profile;

import de.paladinsinn.torg.cen.web.AccountMenus;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

import java.io.IOException;

/**
 * Signs a user out who closed the own account on the profile pages of {@code torg-security} (ADR-064, ADR-065). In CEN,
 * only an administrator restores an account, so a closed account has nothing left to do in the session. The use case
 * decided before: a refused or failed closing throws and never gets here. The sign-out is the same as the one of the
 * banner, the sign-out at the identity provider included. The account of somebody else ends no session of the caller.
 */
@Slf4j
@RequiredArgsConstructor
public class OwnAccountClosedInterceptor implements HandlerInterceptor {
    /** The requests that close an account. */
    public static final String CLOSE = AccountMenus.USER_PROFILES + "/*/close";

    private final LogoutSuccessHandler signedOut;

    @Override
    public void postHandle(final HttpServletRequest request, final HttpServletResponse response, final Object handler,
                           final ModelAndView view) throws IOException, ServletException {
        if (!(request.getUserPrincipal() instanceof Authentication user) || !closedOwn(request, user)) {
            return;
        }
        new SecurityContextLogoutHandler().logout(request, response, user);
        signedOut.onLogoutSuccess(request, response, user);
        // The response is the redirect of the sign-out, not the redirect to the closed profile.
        view.clear();
        log.info("Session ended with the own account.");
    }

    private static boolean closedOwn(final HttpServletRequest request, final Authentication user) {
        return user.getAuthorities().stream().filter(UserProfileAuthority.class::isInstance)
                .map(UserProfileAuthority.class::cast)
                .anyMatch(own -> request.getRequestURI().endsWith("/" + own.profileId() + "/close"));
    }
}
