/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

/**
 * Driving port: sends the present state of all catalog entries again (ADR-003, ADR-025). Other systems need it after
 * a data load, which sends no events, after a lost event, and for a new receiver.
 */
public interface CatalogRepeatCommand {
    /**
     * Publishes a {@link CatalogEntryRepeated} for every entry of every area with events, and one
     * {@link CatalogRepeated}. No
     * entry changes, so no revision grows and no audit entry is written.
     *
     * @return the number of entries
     * @throws EditorialCatalogException with the reason {@code DENIED} if the caller is neither a chief editor nor an
     *                                   admin
     */
    int repeatAll();
}
