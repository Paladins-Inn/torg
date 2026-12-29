/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.paging.PageSizeSelector;

import java.util.Map;

/**
 * The page size that a reader chose for the lists of the request (ADR-054), as the request, or for signed-in users the
 * session, tells it. A list without a choice keeps its own default.
 *
 * @param explicit the chosen page size; {@code null} if the reader chose none.
 * @param inUrl    whether the request carried the choice; the links of the pagers then carry it as well, so an
 *                 anonymous reader keeps it without a session.
 */
public record PageSizeChoice(PageSize explicit, boolean inUrl) {
    /** The reader chose nothing. */
    public static final PageSizeChoice NONE = new PageSizeChoice(null, false);

    /**
     * @param fallback the page size of the list without a choice.
     * @return the chosen page size, else the fallback.
     */
    public PageSize size(final PageSize fallback) {
        return explicit == null ? fallback : explicit;
    }

    /**
     * @param url a URL of a list; its query may be missing.
     * @return the URL with the chosen size if the request carried it, else the URL itself.
     */
    public String carry(final String url) {
        if (!inUrl || explicit == null) {
            return url;
        }
        return url + (url.indexOf('?') < 0 ? '?' : '&') + PageSize.PARAMETER + '=' + explicit.value();
    }

    /**
     * @param size  the number of entries of the page of the list.
     * @param total the number of all found entries.
     * @param state the other query parameters of the list.
     * @return the selector of the page size of the list; {@code null} if the page size is no selectable one, which
     *         means the list has a fixed page size.
     */
    public PageSizeSelector selector(final int size, final long total, final Map<String, String> state) {
        return PageSize.ofLimit(size).map(chosen -> new PageSizeSelector(chosen, inUrl, total, state)).orElse(null);
    }
}
