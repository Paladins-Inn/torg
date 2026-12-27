/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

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

/** The contacts of the shared user profiles of the DCIS (ADR-055, ADR-064). */
class SharedProfileContactsTest {
    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");
    private static final String ADDRESS = "syn@example.org";
    private static final String DISCORD_ID = "123456789012345678";

    private final UserProfilePersistencePort profiles = Mockito.mock(UserProfilePersistencePort.class);
    private final SharedProfileContacts contacts = new SharedProfileContacts(profiles);

    private UUID stored(final NotificationChannelPreference preference, final Instant locked, final Instant closed) {
        UUID id = UUID.randomUUID();
        when(profiles.findById(id)).thenReturn(Optional.of(UserProfile.builder().id(id).created(NOW).modified(NOW)
                .email(ADDRESS).discordId(DISCORD_ID).preferredNotificationChannel(preference).locked(locked)
                .closedAt(closed).roles(Set.of()).attributes(Map.of()).build()));
        return id;
    }

    @Test
    void anActiveProfileIsReachedInTheOrderOfItsPreference() {
        assertThat(contacts.contactOf(stored(NotificationChannelPreference.EMAIL, null, null))).hasValueSatisfying(
                contact -> {
                    assertThat(contact.locale()).isNull();
                    assertThat(contact.destinations()).containsExactly(EmailDestination.of(ADDRESS),
                            new DiscordUserDestination(DISCORD_ID));
                });
        assertThat(contacts.contactOf(stored(null, null, null))).hasValueSatisfying(contact ->
                assertThat(contact.destinations()).containsExactly(new DiscordUserDestination(DISCORD_ID),
                        EmailDestination.of(ADDRESS)));
    }

    @Test
    void anUnknownALockedAndAClosedProfileAreNotReached() {
        when(profiles.findById(Mockito.any())).thenReturn(Optional.empty());

        assertThat(contacts.contactOf(UUID.randomUUID())).isEmpty();
        assertThat(contacts.contactOf(stored(null, NOW, null))).isEmpty();
        assertThat(contacts.contactOf(stored(null, null, NOW))).isEmpty();
    }
}
