/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.core.application.paging.PageSizeSelector;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationDetailView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationFormView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationRow;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * View models of the admin pages of the system information (ADR-059). The templates in {@code admin/pages} and the
 * shared fragments of {@code torg-content} render them; JTE needs the types to be public.
 */
public final class SystemInformationPages {
    private SystemInformationPages() {
    }

    /**
     * The overview: the current message, or the hint that there is none.
     *
     * @param chrome  the shared chrome of the admin pages.
     * @param text    the UI texts by key.
     * @param current the detail view of the current message; {@code null} without a current message.
     */
    public record Overview(EditorialViews.Chrome chrome, Function<String, String> text,
                           SystemInformationDetailView current) {
    }

    /**
     * The detail of one message, current or old.
     *
     * @param chrome the shared chrome of the admin pages.
     * @param text   the UI texts by key.
     * @param view   the detail view.
     */
    public record Detail(EditorialViews.Chrome chrome, Function<String, String> text,
                         SystemInformationDetailView view) {
    }

    /**
     * The form of a new or changed message.
     *
     * @param chrome  the shared chrome of the admin pages.
     * @param text    the UI texts by key.
     * @param heading the heading of the page.
     * @param form    the view of the form.
     */
    public record Form(EditorialViews.Chrome chrome, Function<String, String> text, String heading,
                       SystemInformationFormView form) {
    }

    /**
     * The history of the old messages.
     *
     * @param chrome the shared chrome of the admin pages.
     * @param text   the UI texts by key.
     * @param rows   the rows of the shown page.
     * @param pager  the pager below the list.
     */
    public record History(EditorialViews.Chrome chrome, Function<String, String> text,
                          List<SystemInformationRow> rows, Pager pager) {
        /** Copies the rows. */
        public History {
            rows = List.copyOf(rows);
        }
    }

    /**
     * The values of the shared pager {@code torg/paging/pager.jte}.
     *
     * @param page        the shown page, starting at 1.
     * @param pages       the number of pages, at least 1.
     * @param links       the page numbers around the shown page and their URLs.
     * @param firstUrl    the URL of the first page; {@code null} on the first page.
     * @param previousUrl the URL of the previous page; {@code null} on the first page.
     * @param nextUrl     the URL of the next page; {@code null} on the last page.
     * @param lastUrl     the URL of the last page; {@code null} on the last page.
     * @param summary     the summary beside the navigation.
     * @param sizes       the page size of the list and the number of its messages (ADR-054).
     * @param sizeOptions the page sizes of the selector as value and label.
     * @param sizeNote    the note beside the selector that "All" does not show every message; {@code null} for none.
     */
    public record Pager(int page, int pages, Map<Integer, String> links, String firstUrl, String previousUrl,
                        String nextUrl, String lastUrl, String summary, PageSizeSelector sizes,
                        Map<String, String> sizeOptions, String sizeNote) {
        /** @return the value of the active page size */
        public String selectedSize() {
            return sizes.size().value();
        }

        /** @return whether the pager shows the selector of the page size, also for a list with one page. */
        public boolean selectable() {
            return sizes.isShown();
        }
    }
}
