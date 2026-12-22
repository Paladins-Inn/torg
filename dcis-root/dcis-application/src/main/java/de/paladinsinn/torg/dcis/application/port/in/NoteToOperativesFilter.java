/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * Search criteria for notes to operatives (the faction is always given separately).
 *
 * @param text           the text the name contains (case-insensitive); {@code null} or blank for any.
 * @param includeDeleted {@code true} to include deleted notes; only {@code ADMIN}, {@code JUDGE}, and {@code ORGA}
 *                       may ask for them (ADR-007, {@link DeletedEntries}).
 * @author klenkes74
 * @since 2.0.1
 */
public record NoteToOperativesFilter(String text, boolean includeDeleted) {
    /** @return a filter matching all active notes. */
    public static NoteToOperativesFilter all() {
        return new NoteToOperativesFilter(null, false);
    }
}
