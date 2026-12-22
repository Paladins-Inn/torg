/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The user profile does not exist, or the caller has none yet.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public class UserProfileNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param id the id of the profile; {@code null} if the own profile of the caller was asked for.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public UserProfileNotFoundException(final UUID id) {
        super("User profile not found. profile=" + id);
    }
}
