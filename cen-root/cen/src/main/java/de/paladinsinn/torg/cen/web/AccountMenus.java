/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.security.AdminRole;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.web.MessageHistoryOwner;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import de.paladinsinn.torg.core.security.web.UserProfileTexts;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the {@link AccountMenu} of the banner from the roles of the signed-in user (ADR-065): an editor gets the link
 * to the work list, an administrator the links to the system information and the user profiles. Every user with a user
 * profile gets the link to it, labelled with the name of the profile (ADR-064). A reader who is not signed in gets no
 * menu, so the public pages offer no sign-in.
 */
@Component
@RequiredArgsConstructor
public class AccountMenus {
    /** The path of the work list of the editors. */
    public static final String WORK_LIST = "/editor";
    /** The path of the admin pages of the system information. */
    public static final String SYSTEM_INFORMATION = "/admin/system-information";
    /** The path of the profile pages, the same as {@code torg.security.web.base-path}. */
    public static final String USER_PROFILES = "/user-profile";
    /** The path that leads to the own profile. */
    public static final String OWN_PROFILE = USER_PROFILES + "/me";
    /** The storage key of the messages of the tab and the application of their owner (ADR-024). */
    public static final String MESSAGES = "torg.cen";

    private final EditorCallerFactory editors;
    private final OwnProfiles profiles;

    /**
     * @param request the request with the user and the CSRF token.
     * @param t       the texts in the language of the page.
     * @param faction the faction of the page; the work list opens with it if the user edits it.
     * @return the menu, or {@code null} for a user without a page and a profile of its own.
     */
    AccountMenu of(final HttpServletRequest request, final MessageLocalizer t, final String faction) {
        // Spring Security returns no principal for an anonymous reader, and reading it creates no session.
        if (!(request.getUserPrincipal() instanceof Authentication user)) {
            return null;
        }
        String ctx = request.getContextPath();
        List<AccountMenu.Link> links = new ArrayList<>();
        EditorCaller editor = editors.from(user);
        if (editor.isEditor()) {
            links.add(new AccountMenu.Link(ctx + WORK_LIST + (editor.mayEdit(faction) ? "?faction=" + faction : ""),
                    t.text("editor.nav.work-list")));
        }
        if (AdminRole.isHeldBy(user)) {
            links.add(new AccountMenu.Link(ctx + SYSTEM_INFORMATION, t.text("system-information.title")));
            links.add(new AccountMenu.Link(ctx + USER_PROFILES,
                    UserProfileTexts.forLocale(t.locale()).text("user-profile.list.title")));
        }
        String name = profiles.displayName(request, null);
        AccountMenu.Link profile = name == null ? null : new AccountMenu.Link(ctx + OWN_PROFILE, name);
        if (links.isEmpty() && profile == null) {
            return null;
        }
        CsrfToken csrf = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return new AccountMenu(links, profile, historyOwner(user), ctx + "/logout", csrf.getParameterName(),
                csrf.getToken());
    }

    private static String historyOwner(final Authentication user) {
        return user.getAuthorities().stream().filter(UserProfileAuthority.class::isInstance)
                .map(own -> MessageHistoryOwner.ofProfile(MESSAGES, ((UserProfileAuthority) own).profileId()))
                .findFirst().orElse(null);
    }
}
