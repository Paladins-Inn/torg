/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.profile;

import de.paladinsinn.torg.cen.web.AccountMenus;
import de.paladinsinn.torg.cen.web.CenFrame;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.core.security.web.UserProfilePage;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.util.Map;

/**
 * The page frame of the shared profile pages of {@code torg-security} (ADR-064, ADR-065): the layout view
 * {@code cen/layout/userProfile} ({@code torg.security.web.layout-view}) wraps every profile page in the frame of CEN.
 * The JTE templates have no access to beans, so the template calls {@link #frame(UserProfilePage)}, like the layouts of
 * the DCIS and the Torg Codex.
 */
public final class ProfileLayout {
    private static final String EDIT = "/edit";

    private ProfileLayout() {
    }

    /**
     * @param page the profile page.
     * @return the frame of the current request. After a refused form, the links of the language bar lead to the page of
     *         the form, because the address of the request may take no GET request.
     * @throws IllegalStateException outside a request of the web application; the profile pages render only in one.
     */
    public static CenFrame frame(final UserProfilePage page) {
        HttpServletRequest request = request();
        WebApplicationContext context = RequestContextUtils.findWebApplicationContext(request);
        if (context == null) {
            throw new IllegalStateException("The layout of the profile pages needs the web application context.");
        }
        CenFrames frames = context.getBean(CenFrames.class);
        String faction = frames.knownOrNull(request.getParameter(CenFrames.FACTION));
        if ("GET".equals(request.getMethod())) {
            return frames.frame(request, page.t().locale(), page.title(), faction, false);
        }
        return frames.frame(request, page.t().locale(), page.title(), faction,
                formPage(request.getRequestURI().substring(request.getContextPath().length())), Map.of());
    }

    /**
     * The CSRF token for the HTMX requests of the profile pages (ADR-020, ADR-064). Only a signed-in user gets one: the
     * token lives in the session, and a reader without a sign-in never gets a session because of it (ADR-065).
     *
     * @return the token of the current request; {@code null} without a signed-in user or without CSRF protection.
     * @throws IllegalStateException outside a request of the web application.
     */
    public static CsrfToken csrf() {
        HttpServletRequest request = request();
        return request.getUserPrincipal() == null ? null
                : (CsrfToken) request.getAttribute(CsrfToken.class.getName());
    }

    private static HttpServletRequest request() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            throw new IllegalStateException("The layout of the profile pages needs a request.");
        }
        return attributes.getRequest();
    }

    /** The page of the form behind an action such as {@code /user-profile/<id>/roles}: the edit form or the profile. */
    private static String formPage(final String action) {
        int end = action.indexOf('/', AccountMenus.USER_PROFILES.length() + 1);
        return end < 0 || action.endsWith(EDIT) ? action : action.substring(0, end);
    }
}
