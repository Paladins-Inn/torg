/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.paging.PageSizeSelector;
import de.paladinsinn.torg.core.content.paging.PagerLinks;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The model of the pager {@code cen/fragments/pager.jte} below a list (ADR-054): the pages and the choice of the page size.
 * All links keep the parameters of the list.
 *
 * @param links  the pages and their addresses.
 * @param sizes  the choice of the page size with the parameters of the list.
 * @param action the address of the list without parameters.
 */
public record ListPager(PagerLinks links, PageSizeSelector sizes, String action) {
    /** The query parameter of the page. */
    public static final String PAGE = "page";

    /**
     * @param action     the address of the list without parameters.
     * @param parameters the parameters of the list, without the page and the page size, in their order.
     * @param choice     the page size.
     * @param page       the shown page, starting at 1.
     * @param pages      the number of pages.
     * @param total      the number of entries of all pages.
     * @return the pager.
     */
    public static ListPager of(final String action, final Map<String, String> parameters, final PageChoice choice,
                               final int page, final int pages, final long total) {
        Map<String, String> kept = new LinkedHashMap<>(parameters);
        if (choice.requested()) {
            kept.put(PageSize.PARAMETER, choice.parameter());
        }
        return new ListPager(PagerLinks.of(page, pages, number -> address(action, kept, number)),
                new PageSizeSelector(choice.size(), choice.requested(), total, parameters), action);
    }

    private static String address(final String action, final Map<String, String> parameters, final int page) {
        UriComponentsBuilder address = UriComponentsBuilder.fromPath(action);
        parameters.forEach(address::queryParam);
        return address.queryParam(PAGE, page).encode().build().toUriString();
    }

    /**
     * @return whether the list has more than one page.
     */
    public boolean several() {
        return links.pages() > 1;
    }

    /**
     * @param t the texts.
     * @return the page sizes with their labels.
     */
    public Map<String, String> options(final MessageLocalizer t) {
        Map<String, String> options = new LinkedHashMap<>();
        PageSize.VALUES.forEach(value -> options.put(value,
                PageSize.ALL.equals(value) ? t.text("list.size.all") : value));
        return options;
    }

    /**
     * @return the parameters of the list for the form of the page size, which starts at the first page.
     */
    public List<Map.Entry<String, String>> state() {
        return List.copyOf(sizes.state().entrySet());
    }
}
