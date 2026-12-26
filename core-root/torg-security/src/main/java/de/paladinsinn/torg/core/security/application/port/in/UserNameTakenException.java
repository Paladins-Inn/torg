/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

/** The user name of a login belongs to the profile of another identity (ADR-056). */
public class UserNameTakenException extends RuntimeException {
    /** Creates the exception; the message names no user. */
    public UserNameTakenException() {
        super("The user name belongs to another identity.");
    }
}
