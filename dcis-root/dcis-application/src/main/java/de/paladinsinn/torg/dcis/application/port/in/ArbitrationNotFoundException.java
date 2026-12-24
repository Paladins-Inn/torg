/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The arbitration does not exist, or the caller may not see it; both answer the same, so the answer never reveals an
 * arbitration (ADR-060).
 *
 * @author klenkes74
 * @since 2.2.0
 */
public class ArbitrationNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param id the id of the arbitration.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public ArbitrationNotFoundException(final UUID id) {
        super("Arbitration not found. arbitration=" + id);
    }
}
