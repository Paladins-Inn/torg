/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Stores synthetic profiles of the integration tests in the shared user profiles of torg-security (ADR-064), which own
 * the profiles; the DCIS reads them through its directory.
 */
public final class SharedTestProfiles {
    private SharedTestProfiles() {
    }

    /**
     * @param shared    the persistence of the shared profiles.
     * @param directory the directory of the DCIS read model.
     * @param profile   a new profile of the DCIS read model; its core fields and roles are stored.
     * @return the stored profile as the DCIS reads it.
     */
    public static UserProfile store(
            final de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort shared,
            final UserProfilePersistencePort directory, final UserProfile profile) {
        Instant now = Instant.now();
        shared.save(de.paladinsinn.torg.core.security.domain.UserProfile.builder()
                .id(profile.getId()).issuer(profile.getIssuer()).subject(profile.getSubject())
                .userName(profile.getUserName()).name(profile.getName()).email(profile.getEmail())
                .publiclyVisible(profile.isPubliclyVisible()).timeZone(profile.getTimeZone())
                .roles(profile.getRoles().stream().map(UserRole::getGroup).collect(Collectors.toSet()))
                .attributes(Map.of()).created(now).modified(now).build(),
                new ProfileHistoryEvent(UUID.randomUUID(), profile.getId(), null, ProfileHistoryType.CREATED, null,
                        now));
        return directory.findById(profile.getId()).orElseThrow();
    }
}
