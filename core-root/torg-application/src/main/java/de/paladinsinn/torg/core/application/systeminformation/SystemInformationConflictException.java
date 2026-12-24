/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

/**
 * The system information was changed by somebody else in the meantime, or another message became current at the same
 * time (ADR-059).
 */
public class SystemInformationConflictException extends RuntimeException {
    public SystemInformationConflictException(final String message) {
        super(message);
    }

    public SystemInformationConflictException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
