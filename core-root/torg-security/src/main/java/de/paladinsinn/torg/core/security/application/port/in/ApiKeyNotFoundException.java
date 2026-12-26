/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.UUID;

/** The profile has no API key of the id. */
public class ApiKeyNotFoundException extends RuntimeException {
    /**
     * @param id the id of the key.
     */
    public ApiKeyNotFoundException(final UUID id) {
        super("API key not found: " + id);
    }
}
