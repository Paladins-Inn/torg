/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

/**
 * Maps a shared user profile of torg-security to the DCIS read model (ADR-064). The roles of the shared profile are the
 * names of the role groups in lower case ({@code handler}, {@code commander}, {@code orga}, {@code judge}, and
 * {@code admin}); each becomes the {@link UserRole} of the same name, and a name that is no DCIS role is dropped. A
 * closed account is a deactivated profile, and a locked one stays locked. The time stamps are in UTC.
 */
public final class SharedUserProfiles {
    private SharedUserProfiles() {
    }

    /**
     * @param shared            the shared profile.
     * @param blacklist         the ids of the profiles that it blocks; empty for none.
     * @param commanderFactions the slugs of its commander factions; empty for none.
     * @return the DCIS read model of the profile.
     */
    public static UserProfile toDcis(final de.paladinsinn.torg.core.security.domain.UserProfile shared,
                                     final Set<UUID> blacklist, final Set<String> commanderFactions) {
        return UserProfile.builder()
                .id(shared.getId())
                .version(shared.getVersion() == null ? null : Math.toIntExact(shared.getVersion()))
                .created(utc(shared.getCreated()))
                .modified(utc(shared.getModified()))
                .deleted(utc(shared.getClosedAt()))
                .locked(utc(shared.getLocked()))
                .issuer(shared.getIssuer())
                .subject(shared.getSubject())
                .userName(shared.getUserName())
                .name(shared.getName())
                .email(shared.getEmail())
                .publiclyVisible(shared.isPubliclyVisible())
                .roles(UserRole.allOf(shared.getRoles()))
                .blacklist(Set.copyOf(blacklist))
                .commanderFactions(Set.copyOf(commanderFactions))
                .timeZone(shared.getTimeZone())
                .build();
    }

    private static OffsetDateTime utc(final Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}
