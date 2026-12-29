/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The history entries of one domain event, which {@link HistoryWriter} writes after the commit of the action (ADR-053).
 */
public interface HistoryTask {
    /**
     * @return the time of the event.
     */
    Instant occurredAt();

    /**
     * @return the user profile that acted; {@code null} for a job or an automatic step.
     */
    UUID actor();

    /**
     * @return what the entries are about, in their order: for the log and the metrics, so without names and texts.
     */
    List<Line> lines();

    /**
     * Stores all entries in the current transaction. A repetition stores the same entries again, with the same ids, so an
     * entry whose commit was not confirmed is never doubled.
     *
     * @param time     the time of the first entry: the time of the event, or slightly later to keep the order of the
     *                 events of one action. Each following entry is one microsecond later.
     * @param revision the revision of the action in the change log (ADR-066), which the entries keep; {@code null} if the
     *                 action changed no audited object.
     */
    void store(Instant time, Long revision);

    /**
     * Uses the default texts instead of a text of the user from now on. The writer asks for it once, when the database
     * refuses the data of the entries: a text must never cost the trace of an action.
     *
     * @return the entries whose text changes; empty if no entry has a text of the user.
     */
    default List<Line> dropUserText() {
        return List.of();
    }

    /**
     * One entry, as the log and the metrics name it.
     *
     * @param object the id of the data object.
     * @param kind   the kind of the data object, one of a small fixed set: the tag of the metrics.
     * @param entry  the kind of the entry, never its text.
     */
    record Line(UUID object, String kind, String entry) {
    }
}
