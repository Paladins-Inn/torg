/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.core.content.paging.PagerLinks;

import java.util.List;

/**
 * The model of the work list {@code cen/pages/editorWorkList.jte} (ADR-065).
 *
 * @param frame    the page frame.
 * @param factions the factions of the editor.
 * @param states   the filter of the states; the first choice is empty for all.
 * @param kinds    the filter of the kinds; the first choice is empty for all.
 * @param notice   whether the list shows only articles with a notice.
 * @param count    the number of found articles as text.
 * @param jumps    the states with articles and where they start; empty for a list with one page.
 * @param groups   the articles of the page by state; only states with articles.
 * @param paging   the values of the pager.
 */
public record WorkListPage(EditorFrame frame, List<Choice> factions, List<Choice> states, List<Choice> kinds,
                           boolean notice, String count, List<Jump> jumps, List<Group> groups, PagerLinks paging) {
    /**
     * Copies the lists.
     */
    public WorkListPage {
        factions = List.copyOf(factions);
        states = List.copyOf(states);
        kinds = List.copyOf(kinds);
        jumps = List.copyOf(jumps);
        groups = List.copyOf(groups);
    }

    /**
     * The start of the articles of a state.
     *
     * @param href  the heading of the state on its first page.
     * @param label the state with its number of articles.
     */
    public record Jump(String href, String label) {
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
     * The articles of a state.
     *
     * @param id      the id of the heading.
     * @param title   the heading with the number of found articles of the state on all pages.
     * @param entries the articles, the latest change first.
     */
    public record Group(String id, String title, List<Entry> entries) {
        /**
         * Copies the articles.
         */
        public Group {
            entries = List.copyOf(entries);
        }
    }

    /**
     * An article of the work list.
     *
     * @param href      the editing page.
     * @param title     the title, or a text for an article without title.
     * @param kind      the kind of the source object.
     * @param ced       the Core Earth Date (CED) of the happening, or {@code null}.
     * @param happened  the date of the happening, or {@code null}.
     * @param modified  the time of the last change.
     * @param languages the languages of the variants.
     * @param expiry    when an unedited draft expires, or that it never does; {@code null} for other articles.
     * @param notice    the notice about the source object, or {@code null}.
     */
    public record Entry(String href, String title, String kind, String ced, String happened, String modified, String languages,
                        String expiry, String notice) {
    }
}
