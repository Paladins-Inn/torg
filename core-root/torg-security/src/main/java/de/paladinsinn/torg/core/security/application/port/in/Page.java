/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.List;
import java.util.function.Function;

/**
 * A page of results.
 *
 * @param content       the elements of the page.
 * @param page          the number of the page, from zero.
 * @param size          the size of the page.
 * @param totalElements the number of all elements.
 * @param <T>           the type of the elements.
 */
public record Page<T>(List<T> content, int page, int size, long totalElements) {
    /**
     * Copies the content.
     */
    public Page {
        content = List.copyOf(content);
    }

    /**
     * @return the number of pages, at least one.
     */
    public int totalPages() {
        return (int) Math.max(1, (totalElements + size - 1) / size);
    }

    /**
     * @param mapper the mapping of the elements.
     * @param <R>    the type of the mapped elements.
     * @return the page with the mapped elements.
     */
    public <R> Page<R> map(final Function<T, R> mapper) {
        return new Page<>(content.stream().map(mapper).toList(), page, size, totalElements);
    }
}
