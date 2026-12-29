/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The public teaser of a note to operatives on the bulletin board ({@link BulletinBoardQuery}): only the data that
 * anybody may see. The rumour itself, the internal note, and the factions are not part of it.
 *
 * @param id       the id of the note.
 * @param name     the name of the note.
 * @param start    the start of the validity of the note.
 * @param end      the end of the validity of the note (exclusive).
 * @param imageUrl the title image of the note; {@code null} if there is none.
 * @param ced      the Core Earth Date (CED), or {@code null} (ADR-062).
 * @author klenkes74
 * @since 2.1.1
 */
public record NoteTeaser(UUID id, String name, OffsetDateTime start, OffsetDateTime end, String imageUrl, LocalDate ced) {
}
