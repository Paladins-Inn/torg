/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain.event;

/**
 * An editor deleted articles in one step (ADR-065). The event stays inside the application.
 *
 * @param count the number of the deleted articles, at least 1.
 */
public record ArticlesDeleted(int count) {
    /**
     * Validates the event.
     */
    public ArticlesDeleted {
        if (count < 1) {
            throw new IllegalArgumentException("A deletion without an article is no event.");
        }
    }
}
