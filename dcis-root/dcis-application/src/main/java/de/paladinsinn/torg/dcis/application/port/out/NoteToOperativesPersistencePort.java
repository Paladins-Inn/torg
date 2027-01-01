/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the notes to operatives.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface NoteToOperativesPersistencePort {
    /**
     * @param id the id of the note.
     * @return the note, deleted ones included, if it exists.
     */
    Optional<NoteToOperatives> findById(UUID id);

    /**
     * @param ids the ids of the wanted entries.
     * @return the stored entries with these ids, deleted ones included; unknown ids are absent.
     */
    List<NoteToOperatives> findByIds(Collection<UUID> ids);

    /**
     * @param faction         the faction (tenant) slug; always applied: only notes assigned to it.
     * @param filter          the search criteria.
     * @param publishedBefore only notes published at or before this time; {@code null} for no restriction.
     * @param request         the requested page.
     * @return a page of the matching notes, the latest publish date first, then by name and id.
     */
    Page<NoteToOperatives> search(String faction, NoteToOperativesFilter filter, OffsetDateTime publishedBefore,
                                  PageRequest request);

    /**
     * Stores the note. The use case publishes its domain event afterwards;
     * the central history recorder writes the history entries after the commit (ADR-053).
     *
     * @param note  the note to create or update.
     * @return the persisted note.
     */
    NoteToOperatives save(NoteToOperatives note);
}
