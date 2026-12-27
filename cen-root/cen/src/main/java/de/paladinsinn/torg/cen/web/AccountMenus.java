/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.security.AdminRole;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the {@link AccountMenu} of the banner from the roles of the signed-in user (ADR-065): an editor gets the link
 * to the work list, an administrator the link to the system information. A reader who is not signed in, or a user
 * without one of these roles, gets no menu, so the public pages offer no sign-in.
 */
@Component
@RequiredArgsConstructor
public class AccountMenus {
    /** The path of the work list of the editors. */
    public static final String WORK_LIST = "/editor";
    /** The path of the admin pages of the system information. */
    public static final String SYSTEM_INFORMATION = "/admin/system-information";

    private final EditorCallerFactory editors;

    /**
     * @param request the request with the user and the CSRF token.
     * @param t       the texts in the language of the page.
     * @param faction the faction of the page; the work list opens with it if the user edits it.
     * @return the menu, or {@code null} for a user without a page of its own.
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
        }
        if (links.isEmpty()) {
            return null;
        }
        CsrfToken csrf = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return new AccountMenu(links, ctx + "/logout", csrf.getParameterName(), csrf.getToken());
    }
}
