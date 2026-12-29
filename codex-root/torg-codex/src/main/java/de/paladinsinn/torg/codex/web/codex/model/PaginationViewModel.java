/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pagination bar below a catalog table with more matching entries than the smallest page size
 * ({@link de.paladinsinn.torg.core.application.paging.PageSize#isSelectable(long)}, ADR-021, ADR-054). A table with
 * one page shows the page-size selector without the page navigation. All URLs keep the filters, the search, the sort,
 * and the publication of the table.
 *
 * @param from         number of the first shown entry, starting at {@code 1}
 * @param to           number of the last shown entry
 * @param total        number of matching entries
 * @param page         shown page, starting at {@code 1}
 * @param totalPages   number of pages
 * @param firstUrl     URL of the first page ({@code null} on the first page)
 * @param previousUrl  URL of the previous page ({@code null} on the first page)
 * @param nextUrl      URL of the next page ({@code null} on the last page)
 * @param lastUrl      URL of the last page ({@code null} on the last page)
 * @param pageLinks    page numbers around the shown page
 * @param actionPath   path of the table, the target of the page-size form
 * @param stateParams  query parameters of the table state, repeated as hidden fields of the page-size form
 * @param sizeOptions  options of the page-size selector
 */
public record PaginationViewModel(
        int from,
        int to,
        int total,
        int page,
        int totalPages,
        String firstUrl,
        String previousUrl,
        String nextUrl,
        String lastUrl,
        List<PageLink> pageLinks,
        String actionPath,
        List<QueryParam> stateParams,
        List<SizeOption> sizeOptions) {

    /**
     * @return the page numbers and their URLs in ascending order, as the shared pager {@code torg/paging/pager.jte}
     *         takes them (ADR-054).
     */
    public Map<Integer, String> links() {
        Map<Integer, String> result = new LinkedHashMap<>();
        pageLinks.forEach(link -> result.put(link.number(), link.url()));
        return result;
    }

    /**
     * @return the query parameters of the table state as name and value, for the hidden fields of the page-size form.
     */
    public List<Map.Entry<String, String>> stateEntries() {
        return stateParams.stream().map(param -> Map.entry(param.name(), param.value())).toList();
    }

    /**
     * @return the page sizes as value and label, in the order of the selector.
     */
    public Map<String, String> sizes() {
        Map<String, String> result = new LinkedHashMap<>();
        sizeOptions.forEach(option -> result.put(option.value(), option.label()));
        return result;
    }

    /**
     * @return the value of the active page size; {@code null} if none is marked.
     */
    public String selectedSize() {
        return sizeOptions.stream().filter(SizeOption::selected).map(SizeOption::value).findFirst().orElse(null);
    }

    /**
     * One page number of the bar.
     *
     * @param number  page number
     * @param url     URL of the page
     * @param current the page is the shown page
     */
    public record PageLink(int number, String url, boolean current) {
    }

    /**
     * One query parameter of the table state.
     *
     * @param name  parameter name
     * @param value parameter value
     */
    public record QueryParam(String name, String value) {
    }

    /**
     * One option of the page-size selector.
     *
     * @param value    value of the {@code size} parameter
     * @param label    visible label
     * @param selected the option is the active page size
     */
    public record SizeOption(String value, String label, boolean selected) {
    }
}
