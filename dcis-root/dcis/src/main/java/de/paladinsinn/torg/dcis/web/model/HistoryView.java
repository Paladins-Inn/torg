/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * The history fragment of a data object (ADR-053): filter, entries, paging, and the form to add an entry.
 *
 * @param t                 the localizer for every visible text.
 * @param url               the URL of the fragment; target of the filter, the paging, and the add form.
 * @param csrf              the CSRF token of the add form; {@code null} for anonymous visitors.
 * @param types             the type filter, the first option is "all types".
 * @param includeDeleted    whether deleted entries are listed.
 * @param mayIncludeDeleted whether the caller may ask for deleted entries (ADMIN, JUDGE, ORGA; ADR-007).
 * @param rows              the entries of the page, newest first.
 * @param page              the page, starting at 1.
 * @param pages             the number of pages.
 * @param newerUrl          the page with newer entries; {@code null} on the first page.
 * @param olderUrl          the page with older entries; {@code null} on the last page.
 * @param addTypes          the types the caller may add; empty if the caller may add none.
 * @param data              the text shown again in the add form after an error.
 * @param errors            the localized errors of the add form.
 */
public record HistoryView(
        MessageLocalizer t,
        String url,
        CsrfViewModel csrf,
        List<Option> types,
        boolean includeDeleted,
        boolean mayIncludeDeleted,
        List<HistoryRow> rows,
        int page,
        int pages,
        String newerUrl,
        String olderUrl,
        List<Option> addTypes,
        String data,
        List<String> errors
) {
    /**
     * @return {@code true} if the caller may add entries.
     */
    public boolean mayAdd() {
        return !addTypes.isEmpty();
    }
}
