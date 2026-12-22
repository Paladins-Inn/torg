/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Reads every page of a search and keeps the entries that pass a test, for the choices of a form: the missions of a
 * briefing and the notes of a report at a date. The rule of the date needs the period of the entry, which the store
 * holds as text, so the test runs here and not in the query.
 *
 * @author klenkes74
 * @since 2.0.1
 */
final class SelectableEntries {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private SelectableEntries() {
    }

    /** The size of the pages read. */
    static final int PAGE_SIZE = 100;

    /**
     * @param search the search of one page.
     * @param test   the test an entry passes.
     * @param <T>    the type of the entries.
     * @return the entries of all pages that pass the test, in the order of the search.
     */
    static <T> List<T> of(final Function<PageRequest, Page<T>> search, final Predicate<T> test) {
        List<T> result = new ArrayList<>();
        int page = 0;
        Page<T> current;
        do {
            current = search.apply(new PageRequest(page++, PAGE_SIZE));
            current.content().stream().filter(test).forEach(result::add);
        } while (page < current.totalPages());
        return List.copyOf(result);
    }
}
