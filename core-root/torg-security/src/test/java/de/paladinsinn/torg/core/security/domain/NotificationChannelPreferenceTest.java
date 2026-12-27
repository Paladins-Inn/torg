/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.core.security.domain.NotificationChannelPreference.DISCORD;
import static de.paladinsinn.torg.core.security.domain.NotificationChannelPreference.EMAIL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The preferred notification channel of a user profile and the order of delivery (ADR-055). */
class NotificationChannelPreferenceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T10:00:00Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-27T11:00:00Z"), ZoneOffset.UTC);

    @Test
    void withoutAPreferenceDiscordComesFirst() {
        assertThat(NotificationChannelPreference.deliveryOrder(null)).containsExactly(DISCORD, EMAIL);
    }

    @Test
    void thePreferredChannelComesFirstAndTheOtherIsTheFallback() {
        assertThat(NotificationChannelPreference.deliveryOrder(DISCORD)).containsExactly(DISCORD, EMAIL);
        assertThat(NotificationChannelPreference.deliveryOrder(EMAIL)).containsExactly(EMAIL, DISCORD);
    }

    @Test
    void theValuesAreTheLowerCaseNames() {
        assertThat(DISCORD.value()).isEqualTo("discord");
        assertThat(EMAIL.value()).isEqualTo("email");
    }

    @Test
    void aValueOfTheApiOrAFormNamesAChannelOrNoPreference() {
        assertThat(NotificationChannelPreference.fromValue(null)).isNull();
        assertThat(NotificationChannelPreference.fromValue(" ")).isNull();
        assertThat(NotificationChannelPreference.fromValue("none")).isNull();
        assertThat(NotificationChannelPreference.fromValue(" NONE ")).isNull();
        assertThat(NotificationChannelPreference.fromValue("discord")).isEqualTo(DISCORD);
        assertThat(NotificationChannelPreference.fromValue(" Email ")).isEqualTo(EMAIL);
        assertThatThrownBy(() -> NotificationChannelPreference.fromValue("pigeon"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aProfileOrdersItsChannelsByItsPreference() {
        UserProfile profile = UserProfile.newFor(UUID.randomUUID(), new UserProfile.Identity("https://idp.invalid",
                "syn-sub"), "syn-user", "Syn User", null, Set.of(), null, CLOCK);

        assertThat(profile.getPreferredNotificationChannel()).isNull();
        assertThat(profile.notificationChannelOrder()).containsExactly(DISCORD, EMAIL);

        UserProfile byEmail = profile.withPreferredNotificationChannel(EMAIL, LATER);

        assertThat(byEmail.getPreferredNotificationChannel()).isEqualTo(EMAIL);
        assertThat(byEmail.notificationChannelOrder()).containsExactly(EMAIL, DISCORD);
        assertThat(byEmail.getModified()).isEqualTo(LATER.instant());
        assertThat(byEmail.withPreferredNotificationChannel(null, LATER).getPreferredNotificationChannel()).isNull();
        assertThat(byEmail.toString()).doesNotContain("EMAIL");
    }
}
