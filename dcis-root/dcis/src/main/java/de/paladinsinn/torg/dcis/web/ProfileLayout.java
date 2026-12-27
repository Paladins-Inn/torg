/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.web.MessageHistoryOwner;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * The DCIS layout of the shared profile pages of torg-security (ADR-064): the layout view
 * {@code dcis/layout/userProfile} ({@code torg.security.web.layout-view}) wraps every profile page in the page frame
 * and the sidebar of the DCIS and needs their data. The JTE templates have no access to beans, so the template calls
 * {@link #frame()}, like the reader layout of the Torg Codex.
 */
public final class ProfileLayout {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private ProfileLayout() {
    }

    /**
     * The opaque owner of the notification history of the tab (ADR-024), from the user profile of the sign-in in the
     * security context.
     *
     * @return the owner; {@code null} without a profile, so the history stays off.
     */
    public static String historyOwner() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? null : authentication.getAuthorities().stream()
                .filter(UserProfileAuthority.class::isInstance).map(UserProfileAuthority.class::cast)
                .map(profile -> MessageHistoryOwner.ofProfile("torg.dcis", profile.profileId()))
                .findFirst().orElse(null);
    }

    /**
     * @return the layout data of the current request: the signed-in user, the faction of the session, the notification
     *         of the request, and the language.
     * @throws IllegalStateException outside a request of the web application; the profile pages render only in one.
     */
    public static Frame frame() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            throw new IllegalStateException("The DCIS layout of the profile pages needs a request.");
        }
        HttpServletRequest request = attributes.getRequest();
        WebApplicationContext context = RequestContextUtils.findWebApplicationContext(request);
        if (context == null) {
            throw new IllegalStateException("The DCIS layout of the profile pages needs the web application context.");
        }
        OperativeCallerFactory callers = context.getBean(OperativeCallerFactory.class);
        FactionSelection selection = context.getBean(FactionSelection.class);
        DcisViewMapper views = context.getBean(DcisViewMapper.class);
        return views.frame(request, callers.from(SecurityContextHolder.getContext().getAuthentication()),
                selection.current(request));
    }
}
