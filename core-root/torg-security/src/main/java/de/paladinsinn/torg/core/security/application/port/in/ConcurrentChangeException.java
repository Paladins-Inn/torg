/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.UUID;

/** The object changed since the user opened it (optimistic locking). */
public class ConcurrentChangeException extends RuntimeException {
    /**
     * @param id       the id of the object.
     * @param expected the version the user opened.
     * @param actual   the stored version.
     */
    public ConcurrentChangeException(final UUID id, final Long expected, final Long actual) {
        super("Changed concurrently: " + id + ", expected=" + expected + ", actual=" + actual);
    }
}
