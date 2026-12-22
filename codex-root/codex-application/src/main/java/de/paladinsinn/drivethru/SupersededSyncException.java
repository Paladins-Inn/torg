/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

/**
 * Signals that an in-flight DriveThruRPG library synchronization was superseded by logout or a newer
 * login/reload generation and must terminate without writing to the library cache (FR-011, FR-012).
 */
public class SupersededSyncException extends RuntimeException {

    /**
     * Creates a new supersession exception with a non-sensitive diagnostic reason.
     *
     * <p>Explicit constructor: it only passes the message to super(...); @StandardException would add unwanted constructors.
     *
     * @param message diagnostic reason
     */
    public SupersededSyncException(final String message) {
        super(message);
    }
}
