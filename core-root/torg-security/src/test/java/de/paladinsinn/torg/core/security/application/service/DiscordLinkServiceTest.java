/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.DiscordIdTakenException;
import de.paladinsinn.torg.core.security.application.port.in.IssuedLinkCode;
import de.paladinsinn.torg.core.security.application.port.in.LinkCodeInvalidException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.LinkCode;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The link of a Discord account by a one-time code (ADR-064): issue, confirm once within ten minutes, unique Discord
 * id, unlink, and the lookup of the bot. New behaviour, no DCIS original. All data is synthetic.
 */
class DiscordLinkServiceTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final String DISCORD_ID = "123456789012345678";
    private static final UUID OWN_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final SecurityCaller OWNER = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of());
    private static final SecurityCaller ADMIN = new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-admin",
            Set.of(Fixtures.ADMIN));
    private static final SecretDigest CODES = new HmacSecretDigest(Map.of("k1", Fixtures.KEY), "k1",
            HmacSecretDigest.LINK_CODE_CONTEXT);
    private static final SecretDigest DISCORD = new HmacSecretDigest(Map.of("k1", Fixtures.KEY), "k1",
            HmacSecretDigest.DISCORD_ID_CONTEXT);

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final LinkCodePersistencePort codes = mock(LinkCodePersistencePort.class);
    private final RecordedHistory history = new RecordedHistory();
    private DiscordLinkService service;
    private UserProfile profile;

    @BeforeEach
    void setUp() {
        service = DiscordLinkService.builder().profiles(profiles).codes(codes)
                .access(new ProfileAccess(Fixtures.policy())).codeDigest(CODES).discordIdDigest(DISCORD)
                .linkCodeLifetime(Duration.ofMinutes(10)).random(new SecureRandom()).clock(clock)
                .events(history).build();
        profile = UserProfile.newFor(OWN_ID, new UserProfile.Identity(ISSUER, "sub-own"), "syn-own", null, null,
                Set.of(), null, clock);
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile));
        when(profiles.save(any())).thenAnswer(call -> call.getArgument(0));
        when(profiles.lockAndReadRoles(any(), any())).thenReturn(Fixtures.EVERY_ROLE);
    }

    private LinkCode issue() {
        IssuedLinkCode issued = service.issueCode(OWN_ID, OWNER);
        ArgumentCaptor<LinkCode> stored = ArgumentCaptor.forClass(LinkCode.class);
        verify(codes).replace(stored.capture());
        assertThat(issued.expires()).isEqualTo(MovingClock.START.plus(Duration.ofMinutes(10)));
        assertThat(stored.getValue().codeDigest()).isEqualTo(CODES.digest(issued.code()).value())
                .isNotEqualTo(issued.code());
        when(codes.find(CODES.candidates(issued.code()), LinkCode.DISCORD)).thenReturn(Optional.of(stored.getValue()));
        return stored.getValue();
    }

    @Test
    void theOwnerLinksTheDiscordAccountWithTheCodeOnce() {
        IssuedLinkCode issued = service.issueCode(OWN_ID, OWNER);
        ArgumentCaptor<LinkCode> stored = ArgumentCaptor.forClass(LinkCode.class);
        verify(codes).replace(stored.capture());
        when(codes.find(CODES.candidates(issued.code()), LinkCode.DISCORD)).thenReturn(Optional.of(stored.getValue()));

        assertThat(service.confirm(" " + issued.code().toLowerCase(java.util.Locale.ROOT) + " ", DISCORD_ID))
                .isEqualTo(OWN_ID);

        verify(codes).delete(stored.getValue());
        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        verify(profiles).save(saved.capture());
        assertThat(saved.getValue().getDiscordId()).isEqualTo(DISCORD_ID);
        assertThat(saved.getValue().getDiscordIdDigest()).isEqualTo(DISCORD.digest(DISCORD_ID).value());
        assertThat(history.only().type()).isEqualTo(ProfileHistoryType.DISCORD_LINKED);
        assertThat(history.only().data()).isNull();
    }

    @Test
    void relinkingTheSameAccountIsAllowed() {
        issue();
        when(profiles.findByDiscordIdDigest(any())).thenReturn(Optional.of(profile));
        // The code of the issue helper is unknown here; confirm through the stubbed digest lookup instead.
        LinkCode code = new LinkCode("d", OWN_ID, LinkCode.DISCORD, MovingClock.START.plusSeconds(60));
        when(codes.find(any(), eq(LinkCode.DISCORD))).thenReturn(Optional.of(code));
        assertThat(service.confirm("ABCDEFGH", DISCORD_ID)).isEqualTo(OWN_ID);
    }

    @Test
    void invalidCodesAndTakenAccountsAreRefused() {
        assertThatThrownBy(() -> service.confirm("bad", DISCORD_ID)).isInstanceOf(LinkCodeInvalidException.class);
        assertThatThrownBy(() -> service.confirm("ABCDEFGH", "not-a-snowflake"))
                .isInstanceOf(LinkCodeInvalidException.class);
        when(codes.find(any(), eq(LinkCode.DISCORD))).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.confirm("ABCDEFGH", DISCORD_ID)).isInstanceOf(LinkCodeInvalidException.class);

        LinkCode code = new LinkCode("d", OWN_ID, LinkCode.DISCORD, MovingClock.START.plusSeconds(60));
        when(codes.find(any(), eq(LinkCode.DISCORD))).thenReturn(Optional.of(code));
        UserProfile other = UserProfile.newFor(UUID.randomUUID(), new UserProfile.Identity(ISSUER, "sub-x"), "x",
                null, null, null, null, clock);
        when(profiles.findByDiscordIdDigest(DISCORD.candidates(DISCORD_ID))).thenReturn(Optional.of(other));
        assertThatThrownBy(() -> service.confirm("ABCDEFGH", DISCORD_ID)).isInstanceOf(DiscordIdTakenException.class);

        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile.lock(clock)));
        assertThatThrownBy(() -> service.confirm("ABCDEFGH", DISCORD_ID)).isInstanceOf(LinkCodeInvalidException.class);

        clock.advance(Duration.ofMinutes(1));
        assertThatThrownBy(() -> service.confirm("ABCDEFGH", DISCORD_ID)).isInstanceOf(LinkCodeInvalidException.class);
        verify(profiles, never()).save(any());
    }

    @Test
    void onlyTheOwnerOfAnActiveProfileGetsACode() {
        assertThatThrownBy(() -> service.issueCode(OWN_ID, ADMIN)).isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> service.issueCode(UUID.randomUUID(), OWNER))
                .isInstanceOf(ProfileNotFoundException.class);
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile.lock(clock)));
        assertThatThrownBy(() -> service.issueCode(OWN_ID, OWNER)).isInstanceOf(ProfileAccessDeniedException.class);
        SecurityCaller stranger = new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-x", Set.of());
        assertThatThrownBy(() -> service.issueCode(OWN_ID, stranger)).isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void theOwnerOrTheAdminUnlinksAndTheBotFindsLinkedActiveProfiles() {
        UserProfile linked = profile.withDiscordId(DISCORD_ID, DISCORD.digest(DISCORD_ID).value(), clock);
        assertThat(service.unlink(OWN_ID, OWNER)).isSameAs(profile);
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(linked));
        assertThat(service.unlink(OWN_ID, ADMIN).getDiscordId()).isNull();
        verify(profiles).save(any());
        assertThat(history.only().type()).isEqualTo(ProfileHistoryType.DISCORD_UNLINKED);
        assertThatThrownBy(() -> service.unlink(OWN_ID, SecurityCaller.anonymous()))
                .isInstanceOf(ProfileNotFoundException.class);

        when(profiles.findByDiscordIdDigest(DISCORD.candidates(DISCORD_ID))).thenReturn(Optional.of(linked));
        assertThat(service.findProfile(DISCORD_ID)).contains(linked);
        assertThat(service.findProfile("x")).isEmpty();
        when(profiles.findByDiscordIdDigest(DISCORD.candidates(DISCORD_ID))).thenReturn(Optional.of(linked.lock(clock)));
        assertThat(service.findProfile(DISCORD_ID)).isEmpty();
    }

    @Test
    void aDiscordAccountOfALockedOrClosedProfileIsSuspended() {
        UserProfile linked = profile.withDiscordId(DISCORD_ID, DISCORD.digest(DISCORD_ID).value(), clock);
        assertThat(service.isSuspended("x")).as("a malformed id").isFalse();
        assertThat(service.isSuspended(null)).as("no id").isFalse();
        assertThat(service.isSuspended(DISCORD_ID)).as("no link").isFalse();

        when(profiles.findByDiscordIdDigest(DISCORD.candidates(DISCORD_ID))).thenReturn(Optional.of(linked));
        assertThat(service.isSuspended(DISCORD_ID)).as("an active profile").isFalse();
        when(profiles.findByDiscordIdDigest(DISCORD.candidates(DISCORD_ID))).thenReturn(Optional.of(linked.lock(clock)));
        assertThat(service.isSuspended(DISCORD_ID)).as("a locked profile").isTrue();
        when(profiles.findByDiscordIdDigest(DISCORD.candidates(DISCORD_ID)))
                .thenReturn(Optional.of(linked.close(java.time.Period.ofYears(3), clock)));
        assertThat(service.isSuspended(DISCORD_ID)).as("a closed profile").isTrue();
    }
}
