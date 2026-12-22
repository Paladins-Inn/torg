/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.token;

/**
 * Thrown when a user has no DriveThruRPG API key registered.
 */
public class NoDriveThruRPGAPIKeyDefinedException extends Exception {

    // Explicit constructor: it formats the message for super(...), which Lombok cannot express.
    public NoDriveThruRPGAPIKeyDefinedException(final String user) {
        super(String.format("User '%s' has no DriveThruRPG API key defined.", user));
    }
}

