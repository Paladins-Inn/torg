/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.core.security.application.port.in.IssuedApiKey;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ApiKeyFormat;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The events and the extensions of the role policy in the use cases of the account lifecycle, the API keys, and the
 * Discord link (ADR-056, ADR-060, ADR-064): the closing and the role check of an API key publish their events, a key
 * viewer lists the keys of others, a manager closes others but removes no Discord link, and the Discord id of a profile
 * is readable for a delivery. All data is synthetic.
 */
class ProfileEventsAndRulesTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final UUID OWN_ID = UUID.fromString("0f000000-0000-4000-8000-000000000001");
    private static final SecurityCaller OWNER = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of());
    private static final SecurityCaller JUDGE = new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-judge",
            Set.of(Fixtures.JUDGE));

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final LinkCodePersistencePort codes = mock(LinkCodePersistencePort.class);
    private final ApiKeyPersistencePort keys = mock(ApiKeyPersistencePort.class);
    private final IdentityProviderRolePort idp = mock(IdentityProviderRolePort.class);
    private final UserProfileEventPublisher events = mock(UserProfileEventPublisher.class);
    private final ProfileAccess access = new ProfileAccess(Fixtures.dcisPolicy(true));
    private UserProfile profile;

    @BeforeEach
    void setUp() {
        profile = UserProfile.newFor(OWN_ID, new UserProfile.Identity(ISSUER, "sub-own"), "syn-own", null, null,
                Set.of(Fixtures.JUDGE, Fixtures.HANDLER), null, clock).toBuilder().version(1L).build();
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));
        when(profiles.lockAndReadRoles(any(), any())).thenReturn(Fixtures.EVERY_ROLE);
    }

    private UserProfileEvent published() {
        ArgumentCaptor<UserProfileEvent> event = ArgumentCaptor.forClass(UserProfileEvent.class);
        verify(events, atLeastOnce()).publish(event.capture());
        return event.getValue();
    }

    @Test
    void closingAnAccountPublishesItsRoles() {
        AccountLifecycleService lifecycle = new AccountLifecycleService(profiles, codes, access, Period.ofYears(3),
                clock, UUID::randomUUID, events);
        assertThat(lifecycle.close(OWN_ID, JUDGE).isClosed()).as("a manager closes others").isTrue();
        UserProfileClosed closed = (UserProfileClosed) published();
        assertThat(closed.roles()).containsExactlyInAnyOrder(Fixtures.JUDGE, Fixtures.HANDLER);
        assertThat(closed.actorProfileId()).isEqualTo(JUDGE.profileId());
    }

    @Test
    void closingByTheOperationsPublishesWithoutActor() {
        AccountLifecycleService lifecycle = new AccountLifecycleService(profiles, codes, access, Period.ofYears(3),
                clock, UUID::randomUUID, events);
        assertThat(lifecycle.close(OWN_ID)).isTrue();
        assertThat(((UserProfileClosed) published()).actorProfileId()).isNull();
    }

    @Test
    void theRoleCheckOfAnApiKeyPublishesTheChangeAndKeyViewersListTheKeys() {
        ApiKeyService service = ApiKeyService.builder().persistence(keys).profiles(profiles).identityProvider(idp)
                .access(access).format(new ApiKeyFormat("dcis_"))
                .digest(new HmacSecretDigest(Map.of("k1", Fixtures.KEY), "k1", "dcis-api-key-digest-v1"))
                .lifetime(new ApiKeyLifetime(Period.ofYears(2), Period.ofMonths(3), Set.of(Fixtures.JUDGE)))
                .roleCheckInterval(Duration.ofMinutes(15)).random(new SecureRandom()).clock(clock)
                .ids(UUID::randomUUID).events(events).build();
        when(keys.create(any(), any())).thenAnswer(call -> call.getArgument(0));
        IssuedApiKey issued = service.create(OWN_ID, new ApiKeyDetails("syn", Set.of(Fixtures.JUDGE),
                MovingClock.START.plus(Duration.ofDays(30))), OWNER);
        when(keys.findByPrefix(issued.key().getPrefix())).thenReturn(List.of(issued.key()));
        when(keys.findByOwner(OWN_ID)).thenReturn(List.of(issued.key()));
        when(idp.activeRoles("sub-own")).thenReturn(Optional.of(Set.of(Fixtures.HANDLER)));

        assertThat(service.authenticate(issued.secret())).isPresent();
        UserProfileRolesChanged change = (UserProfileRolesChanged) published();
        assertThat(change.cause()).isEqualTo(RoleChangeCause.API_KEY_CHECK);
        assertThat(change.lost(Fixtures.JUDGE)).isTrue();
        assertThat(change.actorProfileId()).isNull();
        assertThat(service.list(OWN_ID, JUDGE)).containsExactly(issued.key());
    }

    @Test
    void aManagerRemovesNoDiscordLinkAndTheDiscordIdIsReadableForADelivery() {
        DiscordLinkService service = DiscordLinkService.builder().profiles(profiles).codes(codes).access(access)
                .codeDigest(new HmacSecretDigest(Map.of("k1", Fixtures.KEY), "k1", HmacSecretDigest.LINK_CODE_CONTEXT))
                .discordIdDigest(new HmacSecretDigest(Map.of("k1", Fixtures.KEY), "k1",
                        HmacSecretDigest.DISCORD_ID_CONTEXT))
                .linkCodeLifetime(Duration.ofMinutes(10)).random(new SecureRandom()).clock(clock)
                .ids(UUID::randomUUID).build();
        UserProfile linked = profile.withDiscordId("123456789012345678", "digest", clock);
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(linked));

        assertThatThrownBy(() -> service.unlink(OWN_ID, JUDGE)).isInstanceOf(ProfileNotFoundException.class);
        assertThat(service.discordIdOf(OWN_ID)).contains("123456789012345678");
        assertThat(service.discordIdOf(null)).isEmpty();
        assertThat(service.discordIdOf(UUID.randomUUID())).isEmpty();
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(linked.lock(clock)));
        assertThat(service.discordIdOf(OWN_ID)).as("a locked profile gets no delivery").isEmpty();
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile));
        assertThat(service.discordIdOf(OWN_ID)).isEmpty();
    }
}
