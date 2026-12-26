/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;

import java.util.UUID;

/**
 * Driven port: reading the history of the user profiles (ADR-064), table {@code torg_user_profile_history}. The events
 * are written with the changes ({@link UserProfilePersistencePort#save}, {@link ApiKeyPersistencePort}).
 */
public interface ProfileHistoryPersistencePort {
    /**
     * @param profileId the id of the profile.
     * @param request   the requested page.
     * @return a page of the events of the profile, the newest first.
     */
    Page<ProfileHistoryEvent> findByProfile(UUID profileId, PageRequest request);
}
