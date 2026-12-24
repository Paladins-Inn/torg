/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

import java.util.UUID;

/** There is no system information with the id (ADR-059). */
public class SystemInformationNotFoundException extends RuntimeException {
    public SystemInformationNotFoundException(final UUID id) {
        super("There is no system information with the id " + id + ".");
    }
}
