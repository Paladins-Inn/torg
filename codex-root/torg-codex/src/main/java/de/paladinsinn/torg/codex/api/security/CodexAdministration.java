/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.security.LoginReturnTo;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.MessageHistoryOwner;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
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
    /** The path of the page that sends the factions and cosms to other systems again (ADR-025). */
    static final String CATALOG_EVENTS_PATH = "/admin/catalog-events";
    /** The application of the notification history. */
    private static final String HISTORY = "torg.codex";

    private CodexAdministration() {
    }

    /**
     * The entries of the menus.
     *
     * @param profiles          the link to the list of the profiles, or {@code null} if hidden (role {@code admin}).
     * @param systemInformation the link to the system information, or {@code null} if hidden (role {@code admin}).
     * @param editorial         the link to the editorial pages, or {@code null} if hidden (chief editor, editors).
     * @param ownProfile        the link "My profile", or {@code null} without an OIDC sign-in.
     * @param userName          the name of the user profile of the OIDC user ({@link #profileName}), or {@code null}
     *                          without an OIDC sign-in.
     * @param ssoSignIn         the start of the OIDC sign-in for a caller without one, with the current page as the page
     *                          to return to ({@link CodexLoginReturnTo}), or {@code null} if the profile pages are off
     *                          or the caller signed in with OIDC.
     */
    public record Menu(String profiles, String systemInformation, String editorial, String ownProfile,
                       String userName, String ssoSignIn) {
        /** The menu without any entry. */
        public static final Menu NONE = new Menu(null, null, null, null, null, null);

        private Menu named(final String name) {
            return new Menu(profiles, systemInformation, editorial, ownProfile, name, ssoSignIn);
        }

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
        Menu menu = menu(SecurityContextHolder.getContext().getAuthentication(),
                context.getBeanProvider(UserProfileWebSettings.class).getIfAvailable(),
                context.getBeanProvider(ProfileAccess.class).getIfAvailable(),
                context.getBeanProvider(SecurityCallerFactory.class).getIfAvailable(),
                auth -> systemInformationAdmin(context), CodexLoginReturnTo.PAGES.currentPage(request).orElse(null));
        return menu.userName() == null ? menu : menu.named(profileName(menu.userName()));
    }

    /**
     * @return the link to the page that sends the factions and cosms again, or {@code null} if hidden (chief editors and
     *         administrators with an OIDC sign-in, ADR-025).
     */
    public static String catalogEvents() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return CodexSignIns.browserSso(authentication) && ProfileCatalogRepeatPermission.permitted(authentication)
                ? CATALOG_EVENTS_PATH : null;
    }

    /**
     * The opaque owner of the notification history of the tab (ADR-024): the user profile of an OIDC sign-in, or a
     * random value of the session for a sign-in with only the DriveThruRPG key.
     *
     * @return the owner; {@code null} outside a request and for a caller who is not signed in, so the history stays off.
     */
    public static String historyOwner() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (CodexSignIns.browserSso(authentication)) {
            return MessageHistoryOwner.ofProfile(HISTORY, CodexSignIns.profileId(authentication).orElse(null));
        }
        return CodexSignIns.readerLibrary(authentication)
                && RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? MessageHistoryOwner.ofSession(attributes.getRequest().getSession(false)) : null;
    }

    /**
     * The name that the layouts show for the signed-in user: the name of the user profile, read for the current request
     * ({@link OwnProfiles}), so a changed name shows on the next page.
     *
     * @param userName the user name of the sign-in.
     * @return the name of the profile; the user name outside a request, without torg-security, and without a profile.
     */
    public static String profileName(final String userName) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return userName;
        }
        var context = RequestContextUtils.findWebApplicationContext(attributes.getRequest());
        OwnProfiles own = context == null ? null : context.getBeanProvider(OwnProfiles.class).getIfAvailable();
        return own == null ? userName : own.displayName(attributes.getRequest(), userName);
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
