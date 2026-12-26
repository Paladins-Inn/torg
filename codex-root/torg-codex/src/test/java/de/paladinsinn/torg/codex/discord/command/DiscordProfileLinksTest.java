/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.command;

import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.core.security.application.port.in.DiscordIdTakenException;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.LinkCodeInvalidException;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The persistent link of a Discord user to a user profile (ADR-038, ADR-064): the one-time code links the Discord id,
 * the bot registers the DriveThruRPG key stored in the active profile, and users without a linked profile keep the
 * registration in memory.
 */
class DiscordProfileLinksTest {
    private static final String USER = "1001";
    private static final String KEY = "synthetic-drivethru-key";

    private final DiscordLink link = mock(DiscordLink.class);
    private final DiscordRegistrationService registration = mock(DiscordRegistrationService.class);
    private final DiscordSessionRegistry sessions = new DiscordSessionRegistry(Duration.ofHours(12), () -> 0L);
    private final DiscordProfileLinks links = new DiscordProfileLinks(link, registration, sessions);

    private static UserProfile profile(final String key, final boolean locked) {
        UserProfile profile = UserProfile.newFor(UUID.randomUUID(), new UserProfile.Identity("https://issuer.test",
                "synthetic-subject"), "quinn", null, null, Set.of(), null, Clock.systemUTC());
        profile = key == null ? profile : profile.withDriveThruRpgApiKey(key, Clock.systemUTC());
        return locked ? profile.lock(Clock.systemUTC()) : profile;
    }

    @Test
    void aValidCodeLinksAndRegistersTheStoredKeyInsteadOfTheMemoryRegistration() {
        sessions.register(USER, new TestingAuthenticationToken("old", null));
        when(link.findProfile(USER)).thenReturn(Optional.of(profile(KEY, false)));

        assertThat(links.link(USER, " CODE ")).isEqualTo(DiscordProfileLinks.Outcome.LINKED);

        verify(link).confirm("CODE", USER);
        verify(registration).register(USER, KEY);
        assertThat(sessions.find(USER)).isEmpty();
    }

    @Test
    void refusedCodesAndFailuresReportTheirOutcome() {
        when(link.confirm(anyString(), anyString())).thenThrow(new LinkCodeInvalidException())
                .thenThrow(new DiscordIdTakenException()).thenThrow(new IllegalStateException("database"));

        assertThat(links.link(USER, "A")).isEqualTo(DiscordProfileLinks.Outcome.INVALID_CODE);
        assertThat(links.link(USER, "A")).isEqualTo(DiscordProfileLinks.Outcome.TAKEN);
        assertThat(links.link(USER, "A")).isEqualTo(DiscordProfileLinks.Outcome.UNAVAILABLE);
        verify(registration, never()).register(anyString(), anyString());
    }

    @Test
    void onlyAnActiveProfileWithAKeyIsRegistered() {
        when(link.findProfile(USER)).thenReturn(Optional.empty(), Optional.of(profile(null, false)),
                Optional.of(profile(KEY, true)), Optional.of(profile(" ", false)));

        for (int attempt = 0; attempt < 4; attempt++) {
            links.ensureRegistered(USER);
        }

        verify(registration, never()).register(anyString(), anyString());
    }

    @Test
    void aRegistrationInMemoryIsKeptAndAFailingLookupIsHarmless() {
        sessions.register(USER, new TestingAuthenticationToken("memory", null));
        links.ensureRegistered(USER);
        verify(link, never()).findProfile(USER);

        sessions.remove(USER);
        when(link.findProfile(USER)).thenThrow(new IllegalStateException("database"));
        links.ensureRegistered(USER);
        assertThat(links.linked(USER)).isFalse();
    }

    @Test
    void linkedTellsWhetherAProfileBelongsToTheDiscordUser() {
        when(link.findProfile(USER)).thenReturn(Optional.of(profile(null, false)));
        when(link.findProfile("other")).thenReturn(Optional.empty());

        assertThat(links.linked(USER)).isTrue();
        assertThat(links.linked("other")).isFalse();
    }
}
