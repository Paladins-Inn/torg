/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The user profile has no API key of the id (ADR-061).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public class ApiKeyNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param id the id of the key.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public ApiKeyNotFoundException(final UUID id) {
        super("API key not found. key=" + id);
    }
}
