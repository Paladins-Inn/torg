/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.history;

import de.paladinsinn.torg.core.persistence.history.HistoryTask;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import de.paladinsinn.torg.core.security.application.service.ProfileHistoryRecorder;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import org.springframework.context.event.EventListener;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Writes the history of the user profiles from their events (ADR-053, ADR-064), in every application that uses
 * {@code torg-security}: {@link ProfileHistoryRecorder} turns an event into its entry, and {@link HistoryWriter} stores the
 * entry after the commit of the change.
 */
public class ProfileHistoryListener {
    /** The kind of the user profiles in the metrics and the log. */
    public static final String KIND = "user-profile";

    private final ProfileHistoryRecorder recorder;
    private final HistoryWriter writer;

    /**
     * @param recorder turns the events into entries and stores them.
     * @param writer   writes after the commit.
     */
    public ProfileHistoryListener(final ProfileHistoryRecorder recorder, final HistoryWriter writer) {
        this.recorder = Objects.requireNonNull(recorder, "recorder");
        this.writer = Objects.requireNonNull(writer, "writer");
        writer.register(KIND);
    }

    /**
     * @param event the event of a change of a profile.
     */
    @EventListener
    public void on(final UserProfileEvent event) {
        recorder.entryOf(event).ifPresent(entry -> writer.write(new Task(entry)));
    }

    private final class Task implements HistoryTask {
        private final ProfileHistoryEvent entry;

        private Task(final ProfileHistoryEvent entry) {
            this.entry = entry;
        }

        @Override
        public Instant occurredAt() {
            return entry.created();
        }

        @Override
        public UUID actor() {
            return entry.creatorProfileId();
        }

        @Override
        public List<Line> lines() {
            return List.of(new Line(entry.profileId(), KIND, entry.type().name()));
        }

        @Override
        public void store(final Instant time, final Long revision) {
            recorder.store(entry, time, revision);
        }
    }
}
