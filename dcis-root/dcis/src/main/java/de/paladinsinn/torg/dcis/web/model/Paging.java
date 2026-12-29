/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.paging.PageSizeSelector;
import de.paladinsinn.torg.core.content.paging.PagerLinks;
import de.paladinsinn.torg.dcis.application.port.Page;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * The paging of a list, shown by the shared pager fragment {@code torg/paging/pager.jte} (ADR-054).
 *
 * @param page        the current page, starting at 1.
 * @param pages       the number of pages, at least 1.
 * @param total       the number of found entries.
 * @param firstUrl    the URL of the first page; {@code null} on the first page.
 * @param previousUrl the URL of the previous page; {@code null} on the first page.
 * @param nextUrl     the URL of the next page; {@code null} on the last page.
 * @param lastUrl     the URL of the last page; {@code null} on the last page.
 * @param links       the page numbers around the current page and their URLs, in ascending order.
 * @param sizes       the selector of the page size with the list state that its form repeats; {@code null} for a
 *                    list with a fixed page size.
 * @param sizeAction  the list without the paging parameters, the target of the page-size form.
 */
public record Paging(int page, int pages, long total, String firstUrl, String previousUrl, String nextUrl,
                     String lastUrl, Map<Integer, String> links, PageSizeSelector sizes, String sizeAction) {
    /**
     * A paging without the choice of a page size.
     *
     * @param page        the current page, starting at 1.
     * @param pages       the number of pages, at least 1.
     * @param total       the number of found entries.
     * @param firstUrl    the URL of the first page; {@code null} on the first page.
     * @param previousUrl the URL of the previous page; {@code null} on the first page.
     * @param nextUrl     the URL of the next page; {@code null} on the last page.
     * @param lastUrl     the URL of the last page; {@code null} on the last page.
     * @param links       the page numbers around the current page and their URLs, in ascending order.
     */
    public Paging(final int page, final int pages, final long total, final String firstUrl, final String previousUrl,
                  final String nextUrl, final String lastUrl, final Map<Integer, String> links) {
        this(page, pages, total, firstUrl, previousUrl, nextUrl, lastUrl, links, null, null);
    }

    /**
     * @return whether the pager offers the choice of a page size.
     */
    public boolean offersSizes() {
        return sizes != null && sizes.isShown();
    }

    /**
     * @param page the found page (zero based).
     * @param urlOf the URL of a page, starting at 1.
     * @return the paging.
     */
    public static Paging of(final Page<?> page, final IntFunction<String> urlOf) {
        return of(page.page() + 1, page.totalPages(), page.totalElements(), urlOf);
    }

    /**
     * @param current    the current page, starting at 1.
     * @param totalPages the number of pages; less than 1 counts as 1.
     * @param total      the number of found entries.
     * @param urlOf      the URL of a page, starting at 1.
     * @return the paging.
     */
    public static Paging of(final int current, final int totalPages, final long total,
                            final IntFunction<String> urlOf) {
        PagerLinks links = PagerLinks.of(current, totalPages, urlOf);
        return new Paging(links.page(), links.pages(), total, links.firstUrl(), links.previousUrl(), links.nextUrl(),
                links.lastUrl(), links.links());
    }

    /**
     * @param page   the found page (zero based).
     * @param urlOf  the URL of a page, starting at 1, without the page size.
     * @param choice what the reader chose.
     * @return the paging with the selector of the page size.
     */
    public static Paging of(final Page<?> page, final IntFunction<String> urlOf, final PageSizeChoice choice) {
        return of(page.page() + 1, page.totalPages(), page.totalElements(), page.size(), urlOf, choice);
    }

    /**
     * @param current    the current page, starting at 1.
     * @param totalPages the number of pages; less than 1 counts as 1.
     * @param total      the number of found entries.
     * @param size       the number of entries of a page; a number that is no selectable page size gives no selector.
     * @param urlOf      the URL of a page, starting at 1, without the page size.
     * @param choice     what the reader chose.
     * @return the paging with the selector of the page size.
     */
    public static Paging of(final int current, final int totalPages, final long total, final int size,
                            final IntFunction<String> urlOf, final PageSizeChoice choice) {
        Paging plain = of(current, totalPages, total, number -> choice.carry(urlOf.apply(number)));
        UriComponentsBuilder first = UriComponentsBuilder.fromUriString(urlOf.apply(1));
        PageSizeSelector selector = choice.selector(size, total, state(first));
        return new Paging(plain.page(), plain.pages(), total, plain.firstUrl(), plain.previousUrl(), plain.nextUrl(),
                plain.lastUrl(), plain.links(), selector, first.replaceQuery(null).build().toUriString());
    }

    /**
     * @param url a URL of a list.
     * @return the query parameters of the URL without the page and the page size, in their order; a parameter without
     *         a value has the value {@code null}.
     */
    public static Map<String, String> state(final String url) {
        return state(UriComponentsBuilder.fromUriString(url));
    }

    private static Map<String, String> state(final UriComponentsBuilder url) {
        Map<String, String> state = new LinkedHashMap<>();
        url.build().getQueryParams().forEach((name, values) -> {
            if (!PageSize.PARAMETER.equals(name) && !"page".equals(name)) {
                String value = values.getFirst();
                state.put(name, value == null ? null : UriUtils.decode(value, StandardCharsets.UTF_8));
            }
        });
        return state;
    }
}
