/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.paging;

import de.paladinsinn.torg.core.application.paging.PageSize;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The page size that a reader chose for the lists of the Torg Codex (ADR-054): the parameter {@code size} of the request,
 * else the choice of the session, else the page size of the list.
 *
 * <p>A valid parameter is stored in the session attribute {@link PageSize#SESSION_ATTRIBUTE}, so the choice applies to all
 * lists of the application. The Torg Codex keeps the choice of every reader, also of anonymous ones. Only an explicit
 * choice creates a session; reading never does.</p>
 *
 * @param size     the page size of the request.
 * @param explicit whether the size comes from the parameter {@code size} of this request, so page links repeat it.
 */
public record PageSizeChoice(PageSize size, boolean explicit) {
    /**
     * Resolves the page size of a request.
     *
     * @param request  the request, used for the parameter and the session.
     * @param fallback the page size of the list without a choice.
     * @return the page size of the request.
     */
    public static PageSizeChoice of(final HttpServletRequest request, final PageSize fallback) {
        Optional<PageSize> requested = PageSize.of(request.getParameter(PageSize.PARAMETER));
        if (requested.isPresent()) {
            request.getSession(true).setAttribute(PageSize.SESSION_ATTRIBUTE, requested.get().value());
            return new PageSizeChoice(requested.get(), true);
        }
        HttpSession session = request.getSession(false);
        Object stored = session != null ? session.getAttribute(PageSize.SESSION_ATTRIBUTE) : null;
        return new PageSizeChoice(PageSize.resolve(null, stored instanceof String value ? value : null, fallback), false);
    }

    /**
     * @return the page sizes of the selector as value and label, in the order of the selector; the value
     *         {@link PageSize#ALL} reads "All".
     */
    public static Map<String, String> options() {
        Map<String, String> options = new LinkedHashMap<>();
        PageSize.VALUES.forEach(value -> options.put(value, PageSize.ALL.equals(value) ? "All" : value));
        return options;
    }

    /**
     * @return the query parameter of a page link that repeats the size; empty if the reader did not choose it in this
     *         request.
     */
    public String linkParameter() {
        return explicit ? "&" + PageSize.PARAMETER + "=" + size.value() : "";
    }
}
