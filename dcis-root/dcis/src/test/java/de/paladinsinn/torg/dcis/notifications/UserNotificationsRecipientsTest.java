/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** The destinations of a user profile (ADR-055). */
class UserNotificationsRecipientsTest {
    private static UserProfile profile(final String email) {
        return UserProfile.newFor("https://sso.example.org", "syn-subject", "syn-user", "SYN User", email,
                Set.of(UserRole.HANDLER), Clock.systemUTC());
    }

    @Test
    void theDiscordIdComesBeforeTheEmailAddress() {
        var destinations = UserNotificationsRecipients.destinations(profile(" syn@example.org ").getEmail(),
                " 123456789012345678 ", NotificationChannelPreference.deliveryOrder(null));

        assertThat(destinations).hasSize(2);
        assertThat(destinations.get(0)).isEqualTo(new DiscordUserDestination("123456789012345678"));
        assertThat(destinations.get(1)).isEqualTo(EmailDestination.of("syn@example.org"));
    }

    @Test
    void emptyAndUnusableValuesAreLeftOut() {
        var order = NotificationChannelPreference.deliveryOrder(null);
        assertThat(UserNotificationsRecipients.destinations(profile(null).getEmail(), null, order)).isEmpty();
        assertThat(UserNotificationsRecipients.destinations(profile(" ").getEmail(), "", order)).isEmpty();
        assertThat(UserNotificationsRecipients.destinations(profile("a\nb@example.org").getEmail(), "no-id", order))
                .isEmpty();
    }

    @Test
    void aDeactivatedProfileIsNotActive() {
        UserProfile active = profile("syn@example.org");

        assertThat(UserNotificationsRecipients.isActive(active)).isTrue();
        assertThat(UserNotificationsRecipients.isActive(active.toBuilder().deleted(active.getCreated()).build()))
                .isFalse();
        assertThat(UserNotificationsRecipients.isActive(active.toBuilder().locked(active.getCreated()).build()))
                .as("a locked profile gets no notification").isFalse();
    }
}
