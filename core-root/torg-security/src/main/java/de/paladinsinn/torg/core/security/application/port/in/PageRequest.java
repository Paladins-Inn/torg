/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.application.paging.PageSize;

/**
 * A requested page.
 *
 * @param page the number of the page, from zero; negative numbers count as zero.
 * @param size the size of the page, between one and {@value #MAX_SIZE}.
 */
public record PageRequest(int page, int size) {
    /** The largest page, as the web pages select it (ADR-054); the REST API has a smaller limit. */
    public static final int MAX_SIZE = PageSize.MAX_LIMIT;

    /**
     * Normalizes the request.
     */
    public PageRequest {
        page = Math.max(0, page);
        size = Math.clamp(size, 1, MAX_SIZE);
    }

    /**
     * @return the index of the first element of the page.
     */
    public long offset() {
        return (long) page * size;
    }
}
