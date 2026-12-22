/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;

import java.util.UUID;

/**
 * The stored data object has changed since the user opened it: the change is refused, so that no change of another
 * user is overwritten without confirmation (optimistic locking).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public class ConcurrentChangeException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The kind of the data object. */
    private final HistoryOwnerType type;
    /** The id of the data object. */
    private final UUID id;

    /**
     * @param type     the kind of the data object.
     * @param id       the id of the data object.
     * @param expected the version the user opened.
     * @param actual   the version that is stored.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public ConcurrentChangeException(
            final HistoryOwnerType type, final UUID id, final Integer expected, final Integer actual) {
        super("The data object has been changed by another user. type=" + type + ", id=" + id
                + ", expected=" + expected + ", actual=" + actual);
        this.type = type;
        this.id = id;
    }

    /**
     * @return the kind of the data object.
     */
    public HistoryOwnerType getType() {
        return type;
    }

    /**
     * @return the id of the data object.
     */
    public UUID getId() {
        return id;
    }
}
