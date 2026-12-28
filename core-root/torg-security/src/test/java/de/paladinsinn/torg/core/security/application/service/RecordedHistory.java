/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** A publisher of the tests: it keeps the history entries that the real recorder derives from the events. */
public final class RecordedHistory implements UserProfileEventPublisher {
    private final ProfileHistoryRecorder recorder = new ProfileHistoryRecorder(
            mock(ProfileHistoryPersistencePort.class), UUID::randomUUID);
    private final List<ProfileHistoryEvent> entries = new ArrayList<>();

    @Override
    public void publish(final UserProfileEvent event) {
        recorder.entryOf(event).ifPresent(entries::add);
    }

    /** All entries in the order of their events. */
    public List<ProfileHistoryEvent> entries() {
        return List.copyOf(entries);
    }

    /** The one entry of the use case. */
    public ProfileHistoryEvent only() {
        assertThat(entries).hasSize(1);
        return entries.getFirst();
    }
}
