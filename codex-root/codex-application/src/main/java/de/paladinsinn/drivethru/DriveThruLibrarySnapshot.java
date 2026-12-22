/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import java.io.Serializable;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * Immutable, token-free snapshot of a DriveThruRPG library lookup. Only a complete snapshot is cached; an incomplete
 * one lacks the pages DriveThruRPG did not deliver even after the retries (ADR-023).
 *
 * @param productIds deterministically ordered, deduplicated positive DriveThruRPG product IDs
 * @param customerId upstream customer ID, or {@code null} when the library is empty
 * @param loadedAt   completion timestamp
 * @param complete   {@code true} when every library page was delivered
 */
public record DriveThruLibrarySnapshot(
        List<Integer> productIds,
        String customerId,
        Instant loadedAt,
        boolean complete) implements Serializable {

    /**
     * Enforces an immutable, deduplicated positive product list and non-null timestamp.
     *
     * @param productIds positive product IDs
     * @param customerId optional customer ID
     * @param loadedAt   completion timestamp
     */
    public DriveThruLibrarySnapshot {
        Objects.requireNonNull(productIds, "productIds");
        Objects.requireNonNull(loadedAt, "loadedAt");
        LinkedHashSet<Integer> deduplicated = new LinkedHashSet<>();
        for (Integer id : productIds) {
            if (id != null && id > 0) {
                deduplicated.add(id);
            }
        }
        productIds = List.copyOf(deduplicated);
    }

    /**
     * Creates a complete snapshot.
     *
     * <p>Explicit constructor: this record overload marks the snapshot as complete by default.
     *
     * @param productIds positive product IDs
     * @param customerId optional customer ID
     * @param loadedAt   completion timestamp
     */
    public DriveThruLibrarySnapshot(final List<Integer> productIds, final String customerId, final Instant loadedAt) {
        this(productIds, customerId, loadedAt, true);
    }

    /**
     * Builds an immutable deduplicated complete snapshot from collected product IDs.
     *
     * @param productIds collected product IDs
     * @param customerId resolved customer ID, or {@code null}
     * @param loadedAt   completion instant
     * @return immutable snapshot
     */
    public static DriveThruLibrarySnapshot of(
            final Collection<Integer> productIds,
            final String customerId,
            final Instant loadedAt) {
        return of(productIds, customerId, loadedAt, true);
    }

    /**
     * Builds an immutable deduplicated snapshot from collected product IDs.
     *
     * @param productIds collected product IDs
     * @param customerId resolved customer ID, or {@code null}
     * @param loadedAt   completion instant
     * @param complete   {@code true} when every library page was delivered
     * @return immutable snapshot
     */
    public static DriveThruLibrarySnapshot of(
            final Collection<Integer> productIds,
            final String customerId,
            final Instant loadedAt,
            final boolean complete) {
        return new DriveThruLibrarySnapshot(
                productIds == null ? List.of() : List.copyOf(productIds),
                customerId,
                loadedAt,
                complete);
    }
}
