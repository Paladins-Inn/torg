/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * A faction of the Torg Codex names a cosm that the DCIS does not know yet. The event of the cosm may still be under way, so
 * the event of the faction is tried again later (ADR-003).
 */
public class UnknownCosmException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param slug the slug of the cosm.
     */
    public UnknownCosmException(final String slug) {
        super("Unknown cosm: " + slug);
    }
}
