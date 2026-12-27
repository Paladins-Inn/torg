/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The destinations of a user profile (ADR-055): the Discord direct message and the email in the order of the preferred
 * notification channel of the profile. The profile data that does not fit a destination, such as an email address with
 * a control character, is left out.
 *
 * @author klenkes74
 * @since 2.2.0
 */
final class UserNotificationsRecipients {
    private UserNotificationsRecipients() {
    }

    /**
     * @param profile the profile.
     * @return whether the profile is active; a deactivated or locked profile gets no notification.
     */
    static boolean isActive(final UserProfile profile) {
        return profile.isActive();
    }

    /**
     * @param email     the email address of the profile; {@code null} if none.
     * @param discordId the verified Discord id of the profile from the Discord link of torg-security (ADR-064);
     *                  {@code null} if the profile has no link.
     * @param order     the channels in the order of delivery, from the preferred notification channel of the profile.
     * @return the destinations with a usable address in the given order; possibly empty.
     */
    static List<Destination> destinations(final String email, final String discordId,
                                          final List<NotificationChannelPreference> order) {
        List<Destination> destinations = new ArrayList<>(2);
        for (NotificationChannelPreference channel : order) {
            Optional<Destination> destination = channel == NotificationChannelPreference.DISCORD
                    ? discord(discordId) : email(email);
            destination.ifPresent(destinations::add);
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
            // not a Discord id: the profile has the email as its only destination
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
            // unusable address: the Discord id is the only destination
            return Optional.empty();
        }
    }
}
