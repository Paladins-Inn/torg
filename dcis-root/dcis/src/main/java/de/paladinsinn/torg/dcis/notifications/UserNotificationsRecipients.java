/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;

import java.util.ArrayList;
import java.util.List;

/**
 * The destinations of a user profile (ADR-055): the Discord direct message first, then the email. The profile data
 * that does not fit a destination, such as an email address with a control character, is left out.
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
     * @param profile   the profile.
     * @param discordId the verified Discord id of the profile from the Discord link of torg-security (ADR-064);
     *                  {@code null} if the profile has no link.
     * @return the Discord destination, if the profile has a valid Discord id, followed by the email destination, if
     *         it has a valid address; possibly empty.
     */
    static List<Destination> destinations(final UserProfile profile, final String discordId) {
        List<Destination> destinations = new ArrayList<>(2);
        if (discordId != null && !discordId.isBlank()) {
            try {
                destinations.add(new DiscordUserDestination(discordId.strip()));
            } catch (IllegalArgumentException invalid) {
                // not a Discord id: the profile has the email as its only destination
            }
        }
        if (profile.getEmail() != null && !profile.getEmail().isBlank()) {
            try {
                destinations.add(EmailDestination.of(profile.getEmail().strip()));
            } catch (IllegalArgumentException invalid) {
                // unusable address: the Discord id is the only destination
            }
        }
        return destinations;
    }
}
