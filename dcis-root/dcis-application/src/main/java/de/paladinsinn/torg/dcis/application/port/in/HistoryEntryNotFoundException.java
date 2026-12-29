/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * There is no history entry with this id whose changes the caller may read (ADR-053, ADR-066): it does not exist, belongs to
 * another data object, is not visible to the caller, or has no recorded change.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public class HistoryEntryNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param id the id of the entry.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public HistoryEntryNotFoundException(final UUID id) {
        super("No history entry with changes. id=" + id);
    }
}
