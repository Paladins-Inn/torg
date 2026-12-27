/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * The history entries of the user profiles go into the history of the shared profiles (ADR-053, ADR-064).
 */
class SharedProfileHistoryAdapterTest {
    private static final UUID PROFILE = UUID.fromString("90000000-0000-4000-8000-0000000000f1");
    private static final UUID CREATOR = UUID.fromString("90000000-0000-4000-8000-0000000000f2");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T10:15:30Z"), ZoneOffset.UTC);

    @Test
    void anEntryBecomesANoteWithItsVisibilityCreatorTextAndTime() {
        ProfileHistoryPersistencePort history = mock(ProfileHistoryPersistencePort.class);
        HistoryEntry entry = HistoryEntry.of(HistoryOwnerType.USER_PROFILE, PROFILE, CREATOR, HistoryType.PRIVATE,
                "Registered operative 1 for briefing 2", CLOCK);

        HistoryEntry result = new SharedProfileHistoryAdapter(history).append(entry);

        assertThat(result).isSameAs(entry);
        ArgumentCaptor<ProfileHistoryEvent> event = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(history).append(event.capture());
        assertThat(event.getValue()).isEqualTo(new ProfileHistoryEvent(entry.getId(), PROFILE, CREATOR,
                ProfileHistoryType.NOTE, "Registered operative 1 for briefing 2", CLOCK.instant(),
                HistoryVisibility.PRIVATE));
        assertThatNullPointerException().isThrownBy(() -> new SharedProfileHistoryAdapter(null));
    }

    @Test
    void theEntryOfAChangeOfTheProfileBecomesAChangeWithItsVisibilityCreatorTextAndTime() {
        ProfileHistoryPersistencePort history = mock(ProfileHistoryPersistencePort.class);
        HistoryEntry entry = HistoryEntry.of(HistoryOwnerType.USER_PROFILE, PROFILE, CREATOR, HistoryType.PUBLIC,
                "Modified user profile", CLOCK);

        HistoryEntry result = new SharedProfileHistoryAdapter(history).appendChange(entry);

        assertThat(result).isSameAs(entry);
        verify(history).append(new ProfileHistoryEvent(entry.getId(), PROFILE, CREATOR, ProfileHistoryType.MODIFIED,
                "Modified user profile", CLOCK.instant(), HistoryVisibility.PUBLIC));
    }
}
