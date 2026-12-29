/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.web.ListPager;

import java.util.List;
import java.util.Map;

/**
 * The model of the work list {@code cen/pages/editorWorkList.jte} (ADR-065).
 *
 * @param frame     the page frame.
 * @param tabs      the tabs with the number of their articles.
 * @param published whether the shown tab holds the released articles, which have no filter and no column for the state.
 * @param factions  the factions of the editor.
 * @param states    the filter of the states; the first choice is empty for all.
 * @param kinds     the filter of the kinds; the first choice is empty for all.
 * @param notice    whether the list shows only articles with a notice.
 * @param kept      the parameters that a new filter keeps: the tab and the page size.
 * @param all       all parameters of the list; the deletion leads back to them.
 * @param deleteUrl the address of the question before a deletion.
 * @param count     the number of found articles as text.
 * @param entries   the articles of the page.
 * @param pager     the pager.
 */
public record WorkListPage(EditorFrame frame, List<Tab> tabs, boolean published, List<Choice> factions,
                           List<Choice> states, List<Choice> kinds, boolean notice, Map<String, String> kept,
                           Map<String, String> all, String deleteUrl, String count, List<Entry> entries,
                           ListPager pager) {
    /**
     * Copies the lists.
     */
    public WorkListPage {
        tabs = List.copyOf(tabs);
        factions = List.copyOf(factions);
        states = List.copyOf(states);
        kinds = List.copyOf(kinds);
        entries = List.copyOf(entries);
    }

    /**
     * A tab.
     *
     * @param href    the first page of the tab with the same filter.
     * @param label   the name with the number of the articles.
     * @param current whether the page shows the tab.
     */
    public record Tab(String href, String label, boolean current) {
    }

    /**
     * An option of a filter.
     *
     * @param value    the value.
     * @param label    the text.
     * @param selected whether the filter uses it.
     */
    public record Choice(String value, String label, boolean selected) {
    }

    /**
     * An article of the work list.
     *
     * @param id        the id of the article.
     * @param href      the editing page.
     * @param deleteHref the question before the deletion.
     * @param title     the title, or a text for an article without title.
     * @param state     the state.
     * @param kind      the kind of the source object.
     * @param ced       the Core Earth Date (CED) of the happening, or {@code null}.
     * @param happened  the date of the happening, or {@code null}.
     * @param modified  the time of the last change.
     * @param languages the languages of the variants.
     * @param expiry    when an unedited draft expires, or that it never does; {@code null} for other articles.
     * @param notice    the notice about the source object, or {@code null}.
     */
    public record Entry(String id, String href, String deleteHref, String title, String state, String kind, String ced,
                        String happened, String modified, String languages, String expiry, String notice) {
    }
}
