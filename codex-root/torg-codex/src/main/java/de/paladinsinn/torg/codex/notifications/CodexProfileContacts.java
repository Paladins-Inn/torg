/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.notifications;

import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.notifications.api.UserContact;
import de.paladinsinn.torg.core.notifications.api.UserContactResolver;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The contacts of the shared user profiles of torg-security for the central listener of the notifications to users
 * (ADR-055, ADR-064): an active profile is reached by its linked Discord account and its email address, in the order of
 * its preferred notification channel. A locked or closed profile gets nothing; an address that does not fit a
 * destination is left out. The language is the default language of the Torg Codex.
 *
 * @author klenkes74
 * @since 3.2.0
 */
@RequiredArgsConstructor
public class CodexProfileContacts implements UserContactResolver {
    @NonNull
    private final UserProfilePersistencePort profiles;

    @Override
    public Optional<UserContact> contactOf(final UUID profileId) {
        return profiles.findById(profileId).filter(UserProfile::isActive)
                .map(profile -> new UserContact(null, destinations(profile)));
    }

    private static List<Destination> destinations(final UserProfile profile) {
        List<Destination> destinations = new ArrayList<>(2);
        for (NotificationChannelPreference channel : profile.notificationChannelOrder()) {
            (channel == NotificationChannelPreference.DISCORD ? discord(profile.getDiscordId())
                    : email(profile.getEmail())).ifPresent(destinations::add);
        }
        return destinations;
    }

    private static Optional<Destination> discord(final String discordId) {
        if (discordId == null || discordId.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(new DiscordUserDestination(discordId.strip()));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    private static Optional<Destination> email(final String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(EmailDestination.of(email.strip()));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }
}
