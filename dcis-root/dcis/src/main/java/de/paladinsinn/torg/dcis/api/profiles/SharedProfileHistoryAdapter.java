/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.dcis.application.port.out.ProfileHistoryPort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Stores the history entries of the user profiles in the history of the shared profiles of {@code torg-security}
 * (ADR-053, ADR-064): an entry becomes an event of the type {@code NOTE}, a text of an application, or, for a change of
 * the DCIS data of the profile itself, of the type {@code MODIFIED}, with the type of the entry as visibility and its
 * creator, text, and time. The event joins the transaction of the history recorder.
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Slf4j
@RequiredArgsConstructor
public class SharedProfileHistoryAdapter implements ProfileHistoryPort {
    @NonNull
    private final ProfileHistoryPersistencePort history;

    @Override
    public HistoryEntry append(final HistoryEntry entry) {
        return store(entry, ProfileHistoryType.NOTE);
    }

    /** The entry of a change of the DCIS data of the profile becomes an event of the type {@code MODIFIED}. */
    @Override
    public HistoryEntry appendChange(final HistoryEntry entry) {
        return store(entry, ProfileHistoryType.MODIFIED);
    }

    private HistoryEntry store(final HistoryEntry entry, final ProfileHistoryType type) {
        history.append(new ProfileHistoryEvent(entry.getId(), entry.getOwnerId(), entry.getCreator(), type,
                entry.getData(), entry.getCreated().toInstant(), HistoryVisibility.valueOf(entry.getType().name()),
                entry.getRevision()));
        log.debug("Stored history entry of a user profile. profile={}, entry={}, type={}", entry.getOwnerId(),
                entry.getId(), type);
        return entry;
    }
}
