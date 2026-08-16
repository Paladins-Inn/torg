/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.token;

/**
 * Thrown when no valid bearer token can be obtained from the DriveThruRPG API.
 */
public class NoValidTokenException extends Exception {

    public NoValidTokenException() {
        super("No valid token for DriveThruRPG.");
    }

    public NoValidTokenException(final String apiKey) {
        super(String.format("No valid token for DriveThruRPG for apiKey: %s", apiKey));
    }
}

