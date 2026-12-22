/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The operative does not exist (in the faction); the same for unknown ids and ids of other factions.
 */
public class OperativeNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param faction     the faction (tenant).
     * @param operativeId the id of the operative.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public OperativeNotFoundException(final String faction, final UUID operativeId) {
        super("Operative not found. faction=" + faction + ", operative=" + operativeId);
    }
}
