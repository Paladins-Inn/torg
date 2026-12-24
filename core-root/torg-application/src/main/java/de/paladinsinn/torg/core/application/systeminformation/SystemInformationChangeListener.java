/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

/**
 * Driven port: told after every change of the system information (ADR-059), for example to drop a local cache of the
 * bar.
 */
@FunctionalInterface
public interface SystemInformationChangeListener {
    /** A listener that does nothing. */
    SystemInformationChangeListener NO_OP = () -> {
    };

    /** The system information has changed. */
    void changed();
}
