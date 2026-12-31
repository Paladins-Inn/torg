/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.profiles;

import de.paladinsinn.torg.cen.application.port.out.EditorNames;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import lombok.RequiredArgsConstructor;

import java.util.Optional;
import java.util.UUID;

/**
 * The display names of the editors from the shared user profiles of {@code torg-security} (ADR-064, ADR-071).
 */
@RequiredArgsConstructor
public class ProfileEditorNames implements EditorNames {
    private final UserProfilePersistencePort profiles;

    @Override
    public Optional<String> displayName(final UUID profile) {
        return profiles.findById(profile).map(UserProfile::getName).filter(name -> !name.isBlank());
    }
}
