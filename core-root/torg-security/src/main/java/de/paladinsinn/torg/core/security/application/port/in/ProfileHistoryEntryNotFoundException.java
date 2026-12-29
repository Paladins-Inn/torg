/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.UUID;

/**
 * There is no history entry with this id whose changes the caller may read (ADR-053, ADR-066): it does not exist, belongs to
 * another profile, is not visible to the caller, or has no recorded change.
 */
public class ProfileHistoryEntryNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param id the id of the entry.
     */
    public ProfileHistoryEntryNotFoundException(final UUID id) {
        super("No history entry with changes: " + id);
    }
}
