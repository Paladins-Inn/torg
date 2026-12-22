/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The caller may not change the operative.
 */
public class OperativeAccessDeniedException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param caller      the name of the caller.
     * @param operativeId the id of the operative.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public OperativeAccessDeniedException(final String caller, final UUID operativeId) {
        super("The operative is not owned by the user. user=" + caller + ", operative=" + operativeId);
    }
}
