/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A stored profile with a blank email address has no email destination (ADR-055).
 */
class UserNotificationsRecipientsBlankEmailTest {
    @Test
    void aBlankEmailAddressIsLeftOut() {
        UserProfile profile = UserProfile.newFor("https://sso.example.org", "syn-subject", "syn-user", "SYN User",
                "syn@example.org", Set.of(UserRole.HANDLER), Clock.systemUTC()).toBuilder().email("  ").build();

        assertThat(UserNotificationsRecipients.destinations(profile.getEmail(), null,
                NotificationChannelPreference.deliveryOrder(null))).isEmpty();
    }
}
