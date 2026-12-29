/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.Optional;

/**
 * The page size of a list (ADR-054): the one of the request, else the one that a signed-in user chose before, else the
 * one of the list. The session keeps the choice of a signed-in user for all lists. A reader has no session (ADR-065), so the
 * choice of a reader stands only in the address.
 *
 * @param size      the page size.
 * @param requested whether the request holds the page size, so the links of the page keep it.
 */
public record PageChoice(PageSize size, boolean requested) {
    /**
     * @param request  the request.
     * @param fallback the page size without a choice.
     * @return the page size.
     */
    public static PageChoice of(final HttpServletRequest request, final PageSize fallback) {
        Optional<PageSize> wanted = PageSize.of(request.getParameter(PageSize.PARAMETER));
        HttpSession session = request.getUserPrincipal() == null ? null : request.getSession();
        if (session == null) {
            return new PageChoice(wanted.orElse(fallback), wanted.isPresent());
        }
        wanted.ifPresent(size -> session.setAttribute(PageSize.SESSION_ATTRIBUTE, size.value()));
        return new PageChoice(PageSize.resolve(null, (String) session.getAttribute(PageSize.SESSION_ATTRIBUTE), fallback),
                wanted.isPresent());
    }

    /**
     * @return the value for the links of the page; {@code null} if the request holds none.
     */
    public String parameter() {
        return requested ? size.value() : null;
    }
}
