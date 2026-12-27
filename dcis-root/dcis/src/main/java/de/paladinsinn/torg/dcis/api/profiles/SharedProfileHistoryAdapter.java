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
 * (ADR-053, ADR-064): an entry becomes an event of the type {@code NOTE}, a text of an application, with the type of
 * the entry as visibility and its creator, text, and time. The event joins the transaction of the use case.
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
        history.append(new ProfileHistoryEvent(entry.getId(), entry.getOwnerId(), entry.getCreator(),
                ProfileHistoryType.NOTE, entry.getData(), entry.getCreated().toInstant(),
                HistoryVisibility.valueOf(entry.getType().name())));
        log.debug("Stored history entry of a user profile. profile={}, entry={}", entry.getOwnerId(), entry.getId());
        return entry;
    }
}
