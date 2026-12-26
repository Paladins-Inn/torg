/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

/** The link code is malformed, unknown, used, or expired; the answer does not tell which. */
public class LinkCodeInvalidException extends RuntimeException {
    /** Creates the exception. */
    public LinkCodeInvalidException() {
        super("The link code is not valid.");
    }
}
