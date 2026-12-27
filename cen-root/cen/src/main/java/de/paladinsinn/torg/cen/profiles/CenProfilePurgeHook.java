/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.profiles;

import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePurgeHook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

/**
 * Removes the user name of a closed profile from the images of the articles before {@code torg-security} deletes the
 * profile (ADR-042, ADR-064, ADR-065). The images belong to the articles and stay; their owner becomes
 * {@value #DELETED_OWNER}. The owner is the only reference of CEN to a user profile. A failure rolls the purge of the
 * profile back.
 */
@Slf4j
@RequiredArgsConstructor
public class CenProfilePurgeHook implements UserProfilePurgeHook {
    /** The owner of the images of a deleted profile; brackets are not possible in a user name of Keycloak. */
    static final String DELETED_OWNER = "[deleted]";

    private final UserProfilePersistencePort profiles;
    private final ImageCommand images;

    @Override
    public void beforePurge(final UUID profileId) {
        profiles.findById(profileId).ifPresent(profile -> log.info(
                "Images of a user profile released for its purge. profile={}, images={}", profileId,
                images.replaceOwner(profile.getUserName(), DELETED_OWNER)));
    }
}
