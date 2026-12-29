/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.paging;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * The selector of the page size at a list that a database cuts (ADR-054): a small GET form with one select box.
 *
 * @param size      the page size of the shown page.
 * @param requested whether the request carried the page size; only then the links of the list carry it too.
 * @param total     the number of all found entries.
 * @param state     the other query parameters of the list, such as its filters, in their order; the form repeats them as
 *                  hidden fields, without the page. Parameters without a value are left out.
 */
public record PageSizeSelector(PageSize size, boolean requested, long total, Map<String, String> state) {
    /**
     * Copies the state.
     */
    public PageSizeSelector {
        Objects.requireNonNull(size, "size");
        Map<String, String> present = new LinkedHashMap<>(state);
        present.values().removeIf(Objects::isNull);
        state = Collections.unmodifiableMap(present);
    }

    /**
     * @return whether the choice makes a difference for the list; the pager shows the selector only then.
     */
    public boolean isShown() {
        return PageSize.isSelectable(total);
    }

    /**
     * @return whether "all" does not show all entries, because the list has more than {@link PageSize#MAX_LIMIT}; the
     *         pager then shows a note.
     */
    public boolean isCut() {
        return size.isAll() && total > PageSize.MAX_LIMIT;
    }
}
