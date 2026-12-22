/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The note to operatives does not exist (in the faction); the same for unknown ids and ids of other factions
 * (ADR-043).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public class NoteToOperativesNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param faction the faction (tenant) named by the request; {@code null} if it names none.
     * @param id      the id of the note.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public NoteToOperativesNotFoundException(final String faction, final UUID id) {
        super("Note to operatives not found. faction=" + faction + ", note=" + id);
    }
}
