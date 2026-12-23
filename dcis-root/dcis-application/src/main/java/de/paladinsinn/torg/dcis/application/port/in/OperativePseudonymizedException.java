/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The operative is pseudonymized and still retired, so it is frozen (ADR-041): it can not be changed until it is
 * reactivated.
 */
public class OperativePseudonymizedException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param faction     the faction (tenant).
     * @param operativeId the id of the operative.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public OperativePseudonymizedException(final String faction, final UUID operativeId) {
        super("Operative is pseudonymized and retired; reactivate it first. faction=" + faction
                + ", operative=" + operativeId);
    }
}
