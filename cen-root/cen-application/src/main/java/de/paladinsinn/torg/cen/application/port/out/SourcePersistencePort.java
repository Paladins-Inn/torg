/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port of the source copies (ADR-065).
 */
public interface SourcePersistencePort {
    /**
     * @param ref the key of the source object.
     * @return the stored source object with the time of its last event.
     */
    Optional<SourceRecord> find(SourceRef ref);

    /**
     * Reads a source copy and holds it until the end of the transaction: another event and {@link #lockAll} wait.
     *
     * @param ref the key of the source object.
     * @return the stored source object with the times of its events.
     */
    Optional<SourceRecord> lock(SourceRef ref);

    /**
     * Creates or replaces a source copy.
     *
     * @param record the source object with the time of its last event.
     */
    void save(SourceRecord record);

    /**
     * @param refs the keys of source objects.
     * @return the stored source objects among them, in no particular order.
     */
    List<SourceObject> findAll(Collection<SourceRef> refs);

    /**
     * Reads source copies and keeps them unchanged until the end of the transaction: an event of one of them waits, so it
     * sees what the caller stored. Several callers do not wait for each other.
     *
     * @param refs the keys of source objects.
     * @return the stored source objects among them, in no particular order.
     */
    List<SourceObject> lockAll(Collection<SourceRef> refs);

    /**
     * Searches the source objects that an editor may link by a part of their name, ignoring the case: objects that are
     * not deleted, that are no operatives without a consent, and that are decision points, public in the DCIS, or of
     * one of the factions ({@link SourceObject#isLinkableFor(Collection, Instant)}). The filter is part of the query,
     * so the limit counts only linkable objects.
     *
     * @param text     the part of the name; blank for every object.
     * @param factions the factions that the editor edits; not empty.
     * @param now      the current time, for the publish date of the notes.
     * @param limit    the largest number of results.
     * @return the matches, sorted by name.
     */
    List<SourceObject> search(String text, Collection<String> factions, Instant now, int limit);

    /**
     * Deletes the source copies without article whose last event came before the given time. The copy of an operative
     * stays while an article links to the operative or its consent exists, and the copy of a parent stays while a copy
     * names it as its parent.
     *
     * @param before the end of the retention.
     * @return the number of deleted source copies.
     */
    int deleteWithoutArticlesReceivedBefore(Instant before);

    /**
     * @param parent the DCIS id of a parent: a briefing or a mission.
     * @return the stored copies that name it as their parent, in no particular order.
     */
    List<SourceRecord> findByParent(UUID parent);

    /**
     * Removes an operative from the teams of all stored copies, because the consent of its handler ended (ADR-041).
     *
     * @param operative the DCIS id of the operative.
     */
    void forgetTeamMember(UUID operative);
}
