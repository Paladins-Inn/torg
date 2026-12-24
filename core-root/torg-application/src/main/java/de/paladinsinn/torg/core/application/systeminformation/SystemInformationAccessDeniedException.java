/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

/** The caller is no admin of the system information (ADR-059). */
public class SystemInformationAccessDeniedException extends RuntimeException {
    public SystemInformationAccessDeniedException(final String message) {
        super(message);
    }
}
