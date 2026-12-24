/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The operative can not get a new owner (ADR-041): it has an owner already, or it is retired. Only an active operative
 * without owner, for example a pseudonymized one after its reactivation, gets a new owner.
 */
public class OperativeNotAssignableException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param faction     the faction (tenant).
     * @param operativeId the id of the operative.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public OperativeNotAssignableException(final String faction, final UUID operativeId) {
        super("Operative has an owner or is retired; it can not get a new owner. faction=" + faction
                + ", operative=" + operativeId);
    }
}
