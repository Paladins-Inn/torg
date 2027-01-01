/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.token;

/**
 * Thrown when no valid bearer token can be obtained from the DriveThruRPG API.
 */
public class NoValidTokenException extends Exception {

    // Explicit constructor: it only passes a fixed message to super(...); Lombok has no feature for that.
    public NoValidTokenException() {
        super("No valid token for DriveThruRPG.");
    }

    // Explicit constructor: it formats the message for super(...), which Lombok cannot express.
    public NoValidTokenException(final String apiKey) {
        super(String.format("No valid token for DriveThruRPG for apiKey: %s", apiKey));
    }
}

