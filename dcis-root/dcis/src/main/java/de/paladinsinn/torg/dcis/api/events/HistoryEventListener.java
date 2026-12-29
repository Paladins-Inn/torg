/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.core.persistence.history.HistoryTask;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import de.paladinsinn.torg.core.security.history.ProfileHistoryListener;
import de.paladinsinn.torg.dcis.application.service.HistoryRecorder;
import de.paladinsinn.torg.dcis.application.service.PendingHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Hands every domain event with history to the central {@link HistoryRecorder} (ADR-053). The listener is synchronous, so
 * it takes the time of the event and writes the legal entries in the transaction of the use case; a legal entry that
 * cannot be written rolls the change back. All other entries go to the {@link HistoryWriter}, which stores them after the
 * commit and never prevents the change. The toasts and the published events of the use case do not depend on them.
 *
 * @author klenkes74
 * @since 4.1.0
 */
public class HistoryEventListener {
    private final HistoryRecorder recorder;
    private final HistoryWriter writer;
    private final Supplier<Long> revisions;

    /**
     * @param recorder turns the events into entries.
     * @param writer   stores the entries after the commit.
     */
    public HistoryEventListener(final HistoryRecorder recorder, final HistoryWriter writer) {
        this(recorder, writer, () -> null);
    }

    /**
     * @param recorder  turns the events into entries.
     * @param writer    stores the entries after the commit.
     * @param revisions reserves the number of the revision of the running transaction in the change log, for the legal
     *                  entries (ADR-066); the writer knows the revision of the others.
     */
    public HistoryEventListener(final HistoryRecorder recorder, final HistoryWriter writer,
                                final Supplier<Long> revisions) {
        this.recorder = Objects.requireNonNull(recorder, "recorder");
        this.writer = Objects.requireNonNull(writer, "writer");
        this.revisions = Objects.requireNonNull(revisions, "revisions");
        Arrays.stream(HistoryOwnerType.values()).map(HistoryEventListener::kind).forEach(writer::register);
    }

    /**
     * @param event the domain event of a use case.
     */
    @EventListener
    public void on(final HistoryEvent event) {
        if (event.history().entries().stream().anyMatch(EventHistoryEntry::legal)
                && !TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("A legal history entry needs the transaction of its change.");
        }
        PendingHistory pending = recorder.record(event, revisions);
        if (!pending.requested().isEmpty()) {
            writer.write(new Task(pending));
        }
    }

    /** The kind of the user profiles is the one of torg-security: both write into the same history. */
    private static String kind(final HistoryOwnerType type) {
        return type == HistoryOwnerType.USER_PROFILE ? ProfileHistoryListener.KIND : type.getSlug();
    }

    private record Task(PendingHistory pending) implements HistoryTask {
        @Override
        public Instant occurredAt() {
            return pending.occurredAt();
        }

        @Override
        public UUID actor() {
            return pending.actor();
        }

        @Override
        public List<Line> lines() {
            return linesOf(pending.requested());
        }

        @Override
        public List<Line> dropUserText() {
            return linesOf(pending.dropUserText());
        }

        private static List<Line> linesOf(final List<EventHistoryEntry> entries) {
            return entries.stream()
                    .map(entry -> new Line(entry.ownerId(), kind(entry.ownerType()), entry.textKey())).toList();
        }

        @Override
        public void store(final Instant time, final Long revision) {
            pending.store(time, revision);
        }
    }
}
