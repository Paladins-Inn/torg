/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.web.codex.model.CatalogPageRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.util.MultiValueMap;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Resolves the requested page of a catalog table from the query parameters {@code page} and {@code size} and from
 * the page size stored in the HTTP session (ADR-021, ADR-027).
 *
 * <p>A valid {@code size} parameter is stored as session attribute {@link #SESSION_ATTRIBUTE}, so the choice applies
 * to all catalog tables of the session. Without a valid {@code size}, the stored value applies, otherwise
 * {@link CatalogPageRequest#DEFAULT_SIZE}. Only an explicit choice creates a session; reading never does.
 */
final class CatalogPaging {

    /** Session attribute that holds the chosen page size as a {@link String}. */
    static final String SESSION_ATTRIBUTE = "torg.codex.catalog.pageSize";

    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final int MAX_PAGE_DIGITS = 9;

    private CatalogPaging() {
    }

    /**
     * Resolves the requested page and page size.
     *
     * @param params  query parameters of the request
     * @param request the request, used for the session
     * @return the requested page; the page number is clamped to the last page later, when the count is known
     */
    static CatalogPageRequest resolve(final MultiValueMap<String, String> params, final HttpServletRequest request) {
        int page = parsePage(params.getFirst("page"));
        String requested = normalize(params.getFirst("size"));
        if (CatalogPageRequest.isValidSize(requested)) {
            request.getSession(true).setAttribute(SESSION_ATTRIBUTE, requested);
            return new CatalogPageRequest(page, requested, true);
        }
        HttpSession session = request.getSession(false);
        Object stored = session != null ? session.getAttribute(SESSION_ATTRIBUTE) : null;
        String size = stored instanceof String value ? value : CatalogPageRequest.DEFAULT_SIZE;
        return new CatalogPageRequest(page, size, false);
    }

    private static int parsePage(final String raw) {
        String value = raw == null ? "" : raw.trim();
        if (!DIGITS.matcher(value).matches()) {
            return 1;
        }
        // A number too long for an int is beyond any last page; the mapper clamps it to the last page.
        return value.length() > MAX_PAGE_DIGITS ? Integer.MAX_VALUE : Integer.parseInt(value);
    }

    private static String normalize(final String raw) {
        return raw == null ? null : raw.trim().toLowerCase(Locale.ROOT);
    }
}
