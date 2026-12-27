/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.notifications;

import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** The contacts of the shared user profiles of the Torg Codex (ADR-055, ADR-064). */
class CodexProfileContactsTest {
    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");
    private static final String ADDRESS = "syn@example.org";
    private static final String DISCORD_ID = "123456789012345678";

    private final UserProfilePersistencePort profiles = Mockito.mock(UserProfilePersistencePort.class);
    private final CodexProfileContacts contacts = new CodexProfileContacts(profiles);

    private UUID stored(final String email, final String discordId, final NotificationChannelPreference preference,
                        final Instant closed) {
        UUID id = UUID.randomUUID();
        when(profiles.findById(id)).thenReturn(Optional.of(UserProfile.builder().id(id).created(NOW).modified(NOW)
                .email(email).discordId(discordId).preferredNotificationChannel(preference).closedAt(closed)
                .roles(Set.of()).attributes(Map.of()).build()));
        return id;
    }

    @Test
    void thePreferredChannelComesFirst() {
        assertThat(contacts.contactOf(stored(ADDRESS, DISCORD_ID, NotificationChannelPreference.EMAIL, null)))
                .hasValueSatisfying(contact -> assertThat(contact.destinations()).containsExactly(
                        EmailDestination.of(ADDRESS), new DiscordUserDestination(DISCORD_ID)));
        assertThat(contacts.contactOf(stored(ADDRESS, DISCORD_ID, null, null)))
                .hasValueSatisfying(contact -> assertThat(contact.destinations()).containsExactly(
                        new DiscordUserDestination(DISCORD_ID), EmailDestination.of(ADDRESS)));
    }

    @Test
    void aMissingOrUnusableAddressIsLeftOut() {
        assertThat(contacts.contactOf(stored(null, null, NotificationChannelPreference.DISCORD, null)))
                .hasValueSatisfying(contact -> assertThat(contact.destinations()).isEmpty());
        assertThat(contacts.contactOf(stored(" ", " ", null, null)))
                .hasValueSatisfying(contact -> assertThat(contact.destinations()).isEmpty());
        assertThat(contacts.contactOf(stored("a\nb@example.org", "no-snowflake", null, null)))
                .hasValueSatisfying(contact -> assertThat(contact.destinations()).isEmpty());
        assertThat(contacts.contactOf(stored(ADDRESS, null, NotificationChannelPreference.DISCORD, null)))
                .hasValueSatisfying(contact -> assertThat(contact.destinations())
                        .containsExactly(EmailDestination.of(ADDRESS)));
    }

    @Test
    void anUnknownOrClosedProfileIsNotReached() {
        when(profiles.findById(Mockito.any())).thenReturn(Optional.empty());

        assertThat(contacts.contactOf(UUID.randomUUID())).isEmpty();
        assertThat(contacts.contactOf(stored(ADDRESS, DISCORD_ID, null, NOW))).isEmpty();
    }
}
