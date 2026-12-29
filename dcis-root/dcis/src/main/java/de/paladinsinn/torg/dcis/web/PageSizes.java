/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.paging.PageSizeSelector;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.web.model.PageSizeChoice;
import de.paladinsinn.torg.dcis.web.model.Paging;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Map;
import java.util.Optional;
import java.util.function.IntFunction;

/**
 * The one place that decides the page size of the lists of the DCIS (ADR-054): the request parameter {@code size}
 * wins; signed-in readers keep it in the session for all lists, anonymous readers keep it only in the URLs of the
 * pagers, because the DCIS creates no session for them. Without a choice, a list keeps its own default,
 * {@link PageSize#LIST} for lists and {@link PageSize#HISTORY} for histories. The choice "all" is cut at
 * {@link PageSize#MAX_LIMIT}. The REST API does not use it and keeps its limit.
 */
public final class PageSizes {
    /** The attribute of the request that carries the {@link PageSizeChoice} to the view mappers. */
    static final String CHOICE_ATTRIBUTE = PageSizes.class.getName() + ".choice";

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private PageSizes() {
    }

    /**
     * Decides what the reader chose and keeps it for the view mappers of the request, which add the selector to the
     * pagers of the lists that call {@link #paging}.
     *
     * @param request the request.
     * @return the choice of the reader.
     */
    public static PageSizeChoice resolve(final HttpServletRequest request) {
        Optional<PageSize> requested = PageSize.of(request.getParameter(PageSize.PARAMETER));
        boolean signedIn = request.getUserPrincipal() != null;
        HttpSession session = !signedIn ? null : requested.isPresent() ? request.getSession() : request.getSession(false);
        if (session != null && requested.isPresent()) {
            session.setAttribute(PageSize.SESSION_ATTRIBUTE, requested.get().value());
        }
        Optional<PageSize> stored = session == null ? Optional.empty()
                : PageSize.of((String) session.getAttribute(PageSize.SESSION_ATTRIBUTE));
        PageSizeChoice choice = new PageSizeChoice(requested.or(() -> stored).orElse(null), requested.isPresent());
        request.setAttribute(CHOICE_ATTRIBUTE, choice);
        return choice;
    }

    /**
     * @param request  the request.
     * @param page     the page starting at 1; smaller values are treated as 1.
     * @param fallback the page size of the list without a choice of the reader.
     * @return the page request of the list; a page holds at most {@link PageSize#MAX_LIMIT} entries.
     */
    public static PageRequest pageRequest(final HttpServletRequest request, final int page, final PageSize fallback) {
        return PageSupport.pageRequest(page, resolve(request).size(fallback).limit());
    }

    /**
     * @param page  the found page (zero based).
     * @param urlOf the URL of a page, starting at 1, without the page size.
     * @return the paging with the selector of the page size, if a request chose a size and has been resolved by
     *         {@link #resolve}; the plain paging otherwise, for example for a list with a fixed page size.
     */
    public static Paging paging(final Page<?> page, final IntFunction<String> urlOf) {
        return current().map(choice -> Paging.of(page, urlOf, choice)).orElseGet(() -> Paging.of(page, urlOf));
    }

    /**
     * @param current    the current page, starting at 1.
     * @param totalPages the number of pages; less than 1 counts as 1.
     * @param total      the number of found entries.
     * @param size       the number of entries of a page.
     * @param urlOf      the URL of a page, starting at 1, without the page size.
     * @return the paging with the selector of the page size, if the request has been resolved; the plain paging
     *         otherwise.
     */
    public static Paging paging(final int current, final int totalPages, final long total, final int size,
                                final IntFunction<String> urlOf) {
        return current().map(choice -> Paging.of(current, totalPages, total, size, urlOf, choice))
                .orElseGet(() -> Paging.of(current, totalPages, total, urlOf));
    }

    /**
     * @param page  the found page of a history (zero based).
     * @param state the other query parameters of the history, such as its filter.
     * @return the selector of the page size for the history; {@code null} without a resolved request.
     */
    public static PageSizeSelector selector(final Page<?> page, final Map<String, String> state) {
        return current().map(choice -> choice.selector(page.size(), page.totalElements(), state)).orElse(null);
    }

    /**
     * @param url a URL of a list or a history.
     * @return the URL with the chosen size if the request carried it, so a link keeps the choice of an anonymous
     *         reader; the URL itself otherwise.
     */
    public static String carry(final String url) {
        return current().map(choice -> choice.carry(url)).orElse(url);
    }

    private static Optional<PageSizeChoice> current() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes == null ? Optional.empty()
                : Optional.ofNullable((PageSizeChoice) attributes.getAttribute(CHOICE_ATTRIBUTE,
                        RequestAttributes.SCOPE_REQUEST));
    }
}
