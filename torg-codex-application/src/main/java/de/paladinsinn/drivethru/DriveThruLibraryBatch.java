/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import java.util.List;
import java.util.Objects;

/**
 * Single sequential page batch of owned DriveThruRPG product identifiers delivered during library streaming.
 *
 * @param pageNumber 1-based upstream page index
 * @param productIds immutable list of positive product IDs from this page
 * @param customerId first non-null upstream customer ID observed on this page, or {@code null}
 */
public record DriveThruLibraryBatch(
        int pageNumber,
        List<Integer> productIds,
        String customerId) {

    /**
     * Enforces page index and immutable positive product list invariants.
     *
     * @param pageNumber 1-based page number
     * @param productIds positive product IDs
     * @param customerId optional customer ID
     */
    public DriveThruLibraryBatch {
        if (pageNumber < 1) {
            throw new IllegalArgumentException("pageNumber must be >= 1.");
        }
        Objects.requireNonNull(productIds, "productIds");
        productIds = productIds.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
    }
}
