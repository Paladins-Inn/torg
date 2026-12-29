/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * The data of the events of a note to operatives (area {@code note-to-operatives}). The internal note, the start, and
 * the period of validity are not read.
 */
@Getter
@Setter
public abstract class NoteToOperativesEvent extends DcisObjectEvent {
    /** The name of the note. */
    private String name;
    /** The slugs of the factions involved. */
    private List<String> factions;
    /** The rumour. */
    private String description;
    /** The time the note is published to the handlers. */
    private OffsetDateTime publishDate;
    /** The title image, or {@code null}. */
    private String imageUrl;
    /** The Core Earth Date (CED), a day without a time zone, or {@code null}. */
    private LocalDate ced;
}
