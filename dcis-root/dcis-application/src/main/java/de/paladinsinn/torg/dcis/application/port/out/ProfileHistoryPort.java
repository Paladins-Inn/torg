/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;

/**
 * Driven port: the history of the shared user profiles of {@code torg-security} (ADR-053, ADR-064). The history
 * recorder stores the entries of the owner type {@code USER_PROFILE} here, not in the history of the DCIS.
 *
 * @author klenkes74
 * @since 4.1.0
 */
@FunctionalInterface
public interface ProfileHistoryPort {
    /**
     * Stores the entry in the history of the shared profile; joins the transaction of the caller.
     *
     * @param entry the entry; its owner id is the id of the user profile, its type the visibility.
     * @return the stored entry.
     */
    HistoryEntry append(HistoryEntry entry);

    /**
     * Stores the entry of a change of the profile itself, for example of its blacklist, in the history of the shared
     * profile; joins the transaction of the caller, which stored the change. By default it stores the entry like
     * {@link #append}; the adapter of the shared profiles marks it as a change of the profile.
     *
     * @param entry the entry; its owner id is the id of the changed user profile, its type the visibility.
     * @return the stored entry.
     */
    default HistoryEntry appendChange(final HistoryEntry entry) {
        return append(entry);
    }
}
