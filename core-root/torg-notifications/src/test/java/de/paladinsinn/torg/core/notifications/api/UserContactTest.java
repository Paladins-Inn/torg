/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** The contact of a user from the stored addresses (ADR-055). */
class UserContactTest {
    private static final String ADDRESS = "syn@example.org";
    private static final String DISCORD_ID = "123456789012345678";

    @Test
    void thePreferredChannelComesFirst() {
        DiscordUserDestination discord = new DiscordUserDestination(DISCORD_ID);
        EmailDestination email = EmailDestination.of(ADDRESS);

        assertThat(UserContact.of(Locale.GERMAN, " " + DISCORD_ID + " ", " " + ADDRESS + " ", true))
                .satisfies(contact -> assertThat(contact.locale()).isEqualTo(Locale.GERMAN))
                .satisfies(contact -> assertThat(contact.destinations()).containsExactly(discord, email));
        assertThat(UserContact.of(null, DISCORD_ID, ADDRESS, false).destinations()).containsExactly(email, discord);
    }

    @Test
    void emptyAndUnusableAddressesAreLeftOut() {
        assertThat(UserContact.of(null, null, null, true).destinations()).isEmpty();
        assertThat(UserContact.of(null, "", " ", true).destinations()).isEmpty();
        assertThat(UserContact.of(null, "no-id", "a\nb@example.org", true).destinations()).isEmpty();
        assertThat(UserContact.of(null, null, ADDRESS, true).destinations())
                .containsExactly(EmailDestination.of(ADDRESS));
    }
}
