/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Local pages to which the cookie settings return. The value comes from the browser and is not trusted. */
final class LocalPage {
    /** The request parameter that opens the dialog on a page. */
    static final String OPEN = "cookie-settings";
    private static final int MAX_LENGTH = 2048;
    /** Exactly one leading slash, so no host; printable ASCII only; no backslash and no fragment. */
    private static final Pattern LOCAL = Pattern.compile("/(?!/)[!-~&&[^\\\\#]]*");

    private LocalPage() {
    }

    /**
     * @param page     the page as the browser sent it, with the context path; may be {@code null}.
     * @param fallback the page to use if it is no local page.
     * @return the page without the parameter {@value #OPEN}.
     */
    static String of(final String page, final String fallback) {
        return page != null && page.length() <= MAX_LENGTH && LOCAL.matcher(page).matches() ? closed(page) : fallback;
    }

    /**
     * @param page a local page.
     * @return the page with the parameter that opens the dialog.
     */
    static String opened(final String page) {
        return page + (page.indexOf('?') < 0 ? '?' : '&') + OPEN + "=open";
    }

    private static String closed(final String page) {
        int start = page.indexOf('?');
        if (start < 0) {
            return page;
        }
        String query = Arrays.stream(page.substring(start + 1).split("&"))
                .filter(parameter -> !parameter.isEmpty() && !OPEN.equals(parameter)
                        && !parameter.startsWith(OPEN + "="))
                .collect(Collectors.joining("&"));
        return page.substring(0, start) + (query.isEmpty() ? "" : "?" + query);
    }
}
