/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The list of the user profiles as a table or as tiles, and its HTMX result fragment (ADR-056).
 *
 * @param frame             the layout data.
 * @param rows              the profiles of the current page.
 * @param tiles             whether the profiles are shown as tiles.
 * @param roles             the role filter.
 * @param includeDeleted    whether deactivated profiles are listed.
 * @param mayIncludeDeleted whether the viewer may list deactivated profiles (JUDGE, ADMIN).
 * @param listUrl           the same filter as a table.
 * @param tilesUrl          the same filter as tiles.
 * @param page              the current page, starting at 1.
 * @param pages             the number of pages.
 * @param total             the number of profiles.
 * @param previousUrl       the previous page, {@code null} on the first.
 * @param nextUrl           the next page, {@code null} on the last.
 */
public record UserProfileListView(
        Frame frame,
        List<UserProfileRow> rows,
        boolean tiles,
        List<Option> roles,
        boolean includeDeleted,
        boolean mayIncludeDeleted,
        String listUrl,
        String tilesUrl,
        int page,
        int pages,
        long total,
        String previousUrl,
        String nextUrl
) {
}
