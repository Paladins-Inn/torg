/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.UUID;

/** The profile does not exist, or the caller may not see it; a hidden profile answers like a missing one. */
public class ProfileNotFoundException extends RuntimeException {
    /**
     * @param id the id of the profile.
     */
    public ProfileNotFoundException(final UUID id) {
        super("User profile not found: " + id);
    }
}
