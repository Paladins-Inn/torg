/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.security.LoginReturnTo;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.UserProfileWebSettings;
import de.paladinsinn.torg.codex.systeminformation.CodexSystemInformationCallers;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.util.function.Predicate;

/**
 * The menu group <b>Administration</b> and the user menu of the reader layout (ADR-064), like the menu of the DCIS. The
 * JTE templates have no access to beans, so they call {@link #menu()}; it finds the beans of the current request.
 * Without the profile {@code sso} (torg-security off), outside a request, or for visitors without the roles, every entry
 * is hidden.
 */
public final class CodexAdministration {
    /** The path of the editorial pages. */
    static final String EDITORIAL_PATH = "/admin";
    /** The path of the admin page of the system information (ADR-059). */
    static final String SYSTEM_INFORMATION_PATH = "/admin/system-information";

    private CodexAdministration() {
    }

    /**
     * The entries of the menus.
     *
     * @param profiles          the link to the list of the profiles, or {@code null} if hidden (role {@code admin}).
     * @param systemInformation the link to the system information, or {@code null} if hidden (role {@code admin}).
     * @param editorial         the link to the editorial pages, or {@code null} if hidden (chief editor, editors).
     * @param ownProfile        the link "My profile", or {@code null} without an OIDC sign-in.
     * @param userName          the name of the OIDC user, or {@code null} without an OIDC sign-in.
     * @param ssoSignIn         the start of the OIDC sign-in for a caller without one, with the current page as the page
     *                          to return to ({@link CodexLoginReturnTo}), or {@code null} if the profile pages are off
     *                          or the caller signed in with OIDC.
     */
    public record Menu(String profiles, String systemInformation, String editorial, String ownProfile,
                       String userName, String ssoSignIn) {
        /** The menu without any entry. */
        public static final Menu NONE = new Menu(null, null, null, null, null, null);

        /** @return whether the group <b>Administration</b> has at least one entry. */
        public boolean administration() {
            return profiles != null || systemInformation != null || editorial != null;
        }
    }

    /**
     * @return the menu of the current request.
     */
    public static Menu menu() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return Menu.NONE;
        }
        HttpServletRequest request = attributes.getRequest();
        var context = RequestContextUtils.findWebApplicationContext(request);
        if (context == null) {
            return Menu.NONE;
        }
        return menu(SecurityContextHolder.getContext().getAuthentication(),
                context.getBeanProvider(UserProfileWebSettings.class).getIfAvailable(),
                context.getBeanProvider(ProfileAccess.class).getIfAvailable(),
                context.getBeanProvider(SecurityCallerFactory.class).getIfAvailable(),
                auth -> systemInformationAdmin(context), CodexLoginReturnTo.PAGES.currentPage(request).orElse(null));
    }

    /**
     * @param authentication    the authentication of the request; may be {@code null}.
     * @param web               the settings of the profile pages; {@code null} without them.
     * @param access            the access rules of the profiles; {@code null} without torg-security.
     * @param callers           the translation of the authentication; {@code null} without torg-security.
     * @param systemInformation whether the caller maintains the system information.
     * @return the menu.
     */
    static Menu menu(final Authentication authentication, final UserProfileWebSettings web, final ProfileAccess access,
                     final SecurityCallerFactory callers, final Predicate<Authentication> systemInformation) {
        return menu(authentication, web, access, callers, systemInformation, null);
    }

    /**
     * @param authentication    the authentication of the request; may be {@code null}.
     * @param web               the settings of the profile pages; {@code null} without them.
     * @param access            the access rules of the profiles; {@code null} without torg-security.
     * @param callers           the translation of the authentication; {@code null} without torg-security.
     * @param systemInformation whether the caller maintains the system information.
     * @param page              the current page below the context path that the OIDC sign-in returns to; {@code null}
     *                          for none.
     * @return the menu.
     */
    static Menu menu(final Authentication authentication, final UserProfileWebSettings web, final ProfileAccess access,
                     final SecurityCallerFactory callers, final Predicate<Authentication> systemInformation,
                     final String page) {
        if (!CodexSignIns.browserSso(authentication)) {
            return web == null ? Menu.NONE
                    : new Menu(null, null, null, null, null, LoginReturnTo.link(web.loginPath(), page));
        }
        boolean hasProfile = CodexSignIns.profileId(authentication).isPresent();
        String base = web == null ? null : web.basePath();
        boolean listsProfiles = base != null && access != null && callers != null
                && access.listsProfiles(callers.from(authentication));
        return new Menu(listsProfiles ? base : null,
                systemInformation.test(authentication) ? SYSTEM_INFORMATION_PATH : null,
                CodexSignIns.editorial(authentication) ? EDITORIAL_PATH : null,
                base != null && hasProfile ? base + "/me" : null,
                CodexSignIns.userName(authentication), null);
    }

    private static boolean systemInformationAdmin(final WebApplicationContext context) {
        var callers = context.getBeanProvider(CodexSystemInformationCallers.class).getIfAvailable();
        return callers != null && callers.current().admin();
    }
}
