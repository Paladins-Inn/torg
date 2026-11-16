/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

/**
 * Callback invoked sequentially as each page of owned DriveThruRPG products arrives.
 *
 * <p>Implementations may throw {@link SupersededSyncException} to abort an outdated or invalidated
 * background synchronization run before any cache commit occurs.</p>
 */
@FunctionalInterface
public interface LibraryBatchListener {

    /**
     * Handles a newly retrieved library batch prior to fetching the next upstream page.
     *
     * @param batch sequential page batch
     */
    void onBatch(DriveThruLibraryBatch batch);
}
