/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.web.CenFrame;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;

/**
 * The page frame of the editor area: the shared frame plus the CSRF token of the forms and the link to the work list.
 *
 * @param page        the shared page frame.
 * @param csrfName    the name of the CSRF parameter.
 * @param csrfToken   the CSRF token.
 * @param workListUrl the work list of the faction of the page.
 */
public record EditorFrame(CenFrame page, String csrfName, String csrfToken, String workListUrl) {
    /**
     * @param page    the shared page frame.
     * @param request the request with the CSRF token.
     * @return the frame.
     */
    static EditorFrame of(final CenFrame page, final HttpServletRequest request) {
        CsrfToken csrf = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return new EditorFrame(page, csrf.getParameterName(), csrf.getToken(),
                page.ctx() + EditorWorkListController.PATH + "?faction=" + page.faction());
    }
}
