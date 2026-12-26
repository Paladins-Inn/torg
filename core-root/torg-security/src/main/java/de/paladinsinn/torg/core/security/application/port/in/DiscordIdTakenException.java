/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

/** The Discord account is linked to another profile already. */
public class DiscordIdTakenException extends RuntimeException {
    /** Creates the exception; the message names no account. */
    public DiscordIdTakenException() {
        super("The Discord account is linked to another profile.");
    }
}
