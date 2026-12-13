/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port;

import java.util.List;
import java.util.function.Function;

/**
 * Framework-free page of results.
 *
 * @param content       the elements of this page.
 * @param page          the zero-based page number.
 * @param size          the requested page size.
 * @param totalElements the number of elements on all pages.
 * @param <T>           the element type.
 */
public record Page<T>(List<T> content, int page, int size, long totalElements) {
    /**
     * Validates and normalizes the page.
     *
     * @param content       the elements of this page.
     * @param page          the zero-based page number.
     * @param size          the requested page size.
     * @param totalElements the number of elements on all pages.
     */
    public Page {
        content = content == null ? List.of() : List.copyOf(content);
        new PageRequest(page, size);
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements must not be negative: " + totalElements);
        }
    }

    /**
     * @return the number of pages.
     */
    public int totalPages() {
        return (int) ((totalElements + size - 1) / size);
    }

    /**
     * @param mapper the element conversion.
     * @param <R>    the target element type.
     * @return a page with converted elements and the same paging data.
     */
    public <R> Page<R> map(final Function<? super T, ? extends R> mapper) {
        return new Page<>(content.stream().<R>map(mapper).toList(), page, size, totalElements);
    }
}
