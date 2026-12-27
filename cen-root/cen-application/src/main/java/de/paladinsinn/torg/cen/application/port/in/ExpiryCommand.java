/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

/**
 * Driving port of the daily expiry job (ADR-065).
 */
public interface ExpiryCommand {
    /**
     * Deletes the unedited drafts whose lifetime is over, except those of decision points, and the source copies
     * without article whose retention is over.
     *
     * @return the numbers of deleted drafts and source copies.
     */
    ExpiryResult expire();

    /**
     * The result of an expiry run.
     *
     * @param drafts  the number of deleted drafts.
     * @param sources the number of deleted source copies.
     */
    record ExpiryResult(int drafts, int sources) {
    }
}
