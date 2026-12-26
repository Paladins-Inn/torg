/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * Driven port: the history of the user profiles (ADR-053, ADR-064), table {@code torg_user_profile_history}. The events
 * of a change are written with the change ({@link UserProfilePersistencePort#save}, {@link ApiKeyPersistencePort}); a
 * manual entry is written on its own ({@link #append}).
 */
public interface ProfileHistoryPersistencePort {
    /**
     * @param profileId the id of the profile.
     * @param request   the requested page.
     * @return a page of all events of the profile, the newest first.
     */
    default Page<ProfileHistoryEvent> findByProfile(final UUID profileId, final PageRequest request) {
        return findByProfile(profileId, EnumSet.allOf(HistoryVisibility.class), null, request);
    }

    /**
     * @param profileId      the id of the profile.
     * @param visible        the visibilities of the events to read.
     * @param privateCreator also the {@code private} events that this profile created; {@code null} for none.
     * @param request        the requested page.
     * @return a page of the matching events of the profile, the newest first.
     */
    Page<ProfileHistoryEvent> findByProfile(UUID profileId, Set<HistoryVisibility> visible, UUID privateCreator,
                                            PageRequest request);

    /**
     * Stores an event that changes nothing else, for example a manual entry (ADR-053); it joins the transaction of the
     * use case.
     *
     * @param event the event.
     * @return the stored event.
     */
    ProfileHistoryEvent append(ProfileHistoryEvent event);
}
