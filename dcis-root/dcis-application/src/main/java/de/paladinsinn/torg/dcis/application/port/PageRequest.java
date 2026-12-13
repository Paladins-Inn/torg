/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port;

/**
 * Framework-free request for a page of results.
 *
 * @param page the zero-based page number.
 * @param size the page size (at least 1).
 */
public record PageRequest(int page, int size) {
    /**
     * Validates the request.
     *
     * @param page the zero-based page number.
     * @param size the page size (at least 1).
     */
    public PageRequest {
        if (page < 0) {
            throw new IllegalArgumentException("page must not be negative: " + page);
        }
        if (size < 1) {
            throw new IllegalArgumentException("size must be at least 1: " + size);
        }
    }
}
