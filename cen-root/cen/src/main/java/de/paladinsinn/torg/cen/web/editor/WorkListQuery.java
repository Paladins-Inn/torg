/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.WorkListTab;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.cen.web.ListPager;
import de.paladinsinn.torg.core.application.paging.PageSize;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * What the work list of the editors shows (ADR-065): the tab, the filter, the page size, and the page. Every value of a request
 * is checked, and an unknown one counts as none. The pages of the deletion carry the same parameters and build the address of
 * the list from them, so no request decides about an address as a whole.
 *
 * @param faction the faction, or {@code null} for the first one of the editor.
 * @param tab     the tab.
 * @param state   the state, one of the tab {@link WorkListTab#UNPUBLISHED}, or {@code null} for all states of the tab.
 * @param kind    the kind of the source object, or {@code null} for all.
 * @param notice  whether the list shows only articles with a notice.
 * @param size    the page size of the request, or {@code null}.
 * @param page    the page, starting at 1.
 */
record WorkListQuery(String faction, WorkListTab tab, ArticleState state, SourceKind kind, boolean notice,
                     PageSize size, int page) {
    static final String TAB = "tab";
    static final String STATE = "state";
    static final String KIND = "kind";
    static final String NOTICE = "notice";

    /**
     * @param request the request.
     * @return its parameters.
     */
    static WorkListQuery of(final HttpServletRequest request) {
        WorkListTab tab = WorkListTab.of(request.getParameter(TAB));
        String state = request.getParameter(STATE);
        String kind = request.getParameter(KIND);
        return new WorkListQuery(request.getParameter(CenFrames.FACTION), tab,
                tab == WorkListTab.PUBLISHED ? null : tab.states().stream().filter(value -> value.name().equals(state))
                        .findFirst().orElse(null),
                Arrays.stream(SourceKind.values()).filter(value -> value.area().equals(kind)).findFirst().orElse(null),
                "true".equals(request.getParameter(NOTICE)),
                PageSize.of(request.getParameter(PageSize.PARAMETER)).orElse(null),
                number(request.getParameter(ListPager.PAGE)));
    }

    /** The page of the parameter; the first one for a value that is no number. */
    private static int number(final String page) {
        try {
            return Integer.parseInt(page);
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    WorkListQuery withFaction(final String chosen) {
        return new WorkListQuery(chosen, tab, state, kind, notice, size, page);
    }

    WorkListQuery withPage(final int shown) {
        return new WorkListQuery(faction, tab, state, kind, notice, size, shown);
    }

    /**
     * @param other a tab.
     * @return the first page of the tab with the faction, the kind, the notice, and the page size of this one.
     */
    WorkListQuery inTab(final WorkListTab other) {
        return new WorkListQuery(faction, other, null, kind, notice, size, 1);
    }

    /**
     * @return the filter of the use case.
     */
    ArticleFilter filter() {
        return new ArticleFilter(faction, state == null ? tab.states() : Set.of(state), kind, notice);
    }

    /**
     * @return the parameters of the list without the page size and the page; the default tab is missing.
     */
    Map<String, String> parameters() {
        Map<String, String> parameters = new LinkedHashMap<>();
        if (faction != null) {
            parameters.put(CenFrames.FACTION, faction);
        }
        if (tab != WorkListTab.UNPUBLISHED) {
            parameters.put(TAB, tab.value());
        }
        if (state != null) {
            parameters.put(STATE, state.name());
        }
        if (kind != null) {
            parameters.put(KIND, kind.area());
        }
        if (notice) {
            parameters.put(NOTICE, "true");
        }
        return parameters;
    }

    /**
     * @return all parameters: those of {@link #parameters()}, the page size of the request, and the page.
     */
    Map<String, String> all() {
        Map<String, String> all = parameters();
        if (size != null) {
            all.put(PageSize.PARAMETER, size.value());
        }
        all.put(ListPager.PAGE, String.valueOf(page));
        return all;
    }

    /**
     * @param path a path.
     * @return the address with all parameters.
     */
    String url(final String path) {
        UriComponentsBuilder address = UriComponentsBuilder.fromPath(path);
        all().forEach(address::queryParam);
        return address.encode().build().toUriString();
    }
}
