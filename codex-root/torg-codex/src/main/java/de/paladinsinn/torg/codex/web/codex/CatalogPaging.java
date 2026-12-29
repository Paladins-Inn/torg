/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.web.codex.model.CatalogPageRequest;
import de.paladinsinn.torg.codex.web.paging.PageSizeChoice;
import de.paladinsinn.torg.core.application.paging.PageSize;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.MultiValueMap;

import java.util.regex.Pattern;

/**
 * Resolves the requested page of a catalog table from the query parameters {@code page} and {@code size} and from
 * the page size stored in the HTTP session (ADR-021, ADR-027, ADR-054).
 *
 * <p>A valid {@code size} parameter is stored as session attribute {@link PageSize#SESSION_ATTRIBUTE}, so the choice applies
 * to all catalog tables of the session. Without a valid {@code size}, the stored value applies, otherwise
 * {@link CatalogPageRequest#DEFAULT_SIZE}. Only an explicit choice creates a session; reading never does.
 */
final class CatalogPaging {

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
        PageSizeChoice choice = PageSizeChoice.of(request, new PageSize(CatalogPageRequest.DEFAULT_SIZE));
        return new CatalogPageRequest(page, choice.size().value(), choice.explicit());
    }

    private static int parsePage(final String raw) {
        String value = raw == null ? "" : raw.trim();
        if (!DIGITS.matcher(value).matches()) {
            return 1;
        }
        // A number too long for an int is beyond any last page; the mapper clamps it to the last page.
        return value.length() > MAX_PAGE_DIGITS ? Integer.MAX_VALUE : Integer.parseInt(value);
    }
}
