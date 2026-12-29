/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The ordinary history entries of a domain event that wait for the commit of the change (ADR-053). The adapter of the module
 * {@code dcis} stores them in a transaction of their own, and may repeat it: the entries keep their ids, so none is
 * doubled.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class PendingHistory {
    private final HistoryRecorder recorder;
    private final HistoryEvent event;
    private final List<EventHistoryEntry> requested;
    private final Instant occurredAt;
    private List<HistoryEntry> entries;
    private boolean defaultTexts;

    /**
     * @return the entries that the event asks for, in their order.
     */
    public List<EventHistoryEntry> requested() {
        return requested;
    }

    /**
     * @return the time of the first entry: the time of the event.
     */
    public Instant occurredAt() {
        return occurredAt;
    }

    /**
     * @return the user profile that acted; {@code null} for the organisation or an automatic step.
     */
    public UUID actor() {
        return event.history().actor();
    }

    /**
     * Uses the default texts from now on, because the database refuses the text of the user. The entry must not get lost
     * with its text: otherwise a user could act without a trace.
     *
     * @return the entries whose text changes; empty if no entry has a text of the user.
     */
    public List<EventHistoryEntry> dropUserText() {
        if (defaultTexts) {
            return List.of();
        }
        defaultTexts = true;
        return requested.stream().filter(entry -> HistoryRecorder.hasUserText(event, entry)).toList();
    }

    /**
     * Stores the entries; joins the current transaction. It reads the state of the operative and of the user profiles
     * again: an entry never brings data back that was erased after the event ({@link HistoryRecorder}).
     *
     * @param time the time of the first entry; each following entry is one microsecond later, which keeps the order.
     * @return the stored entries, in the order of the event; without the entries of a user profile that is purged.
     */
    public List<HistoryEntry> store(final Instant time) {
        return store(time, null);
    }

    /**
     * Stores the entries like {@link #store(Instant)}, with the revision of the change.
     *
     * @param time     the time of the first entry; each following entry is one microsecond later, which keeps the order.
     * @param revision the revision of the change log (ADR-066); {@code null} if the change has none.
     * @return the stored entries, in the order of the event; without the entries of a user profile that is purged.
     */
    public List<HistoryEntry> store(final Instant time, final Long revision) {
        if (entries == null) {
            entries = recorder.entriesOf(event, requested, time).stream()
                    .map(entry -> entry.toBuilder().revision(revision).build()).toList();
        }
        return recorder.storeAll(event, requested, entries, defaultTexts);
    }
}
