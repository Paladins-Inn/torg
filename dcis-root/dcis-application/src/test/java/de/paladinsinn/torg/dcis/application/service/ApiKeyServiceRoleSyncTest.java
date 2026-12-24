/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.JudgeRoleLost;
import de.paladinsinn.torg.dcis.domain.model.ApiKey;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyDigest;
import de.paladinsinn.torg.dcis.domain.model.ApiKeySecret;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The role check of an API key behaves like every other path that changes the roles (ADR-056, ADR-060, ADR-061): a
 * revoked {@code JUDGE} publishes {@link JudgeRoleLost}, and the change is built on the current state of the profile,
 * so a deactivation during the check is neither undone nor ignored. All data is synthetic.
 */
@ExtendWith(MockitoExtension.class)
class ApiKeyServiceRoleSyncTest {
    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final OffsetDateTime NOW_UTC = OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final String SUBJECT = "sub-syn-judge";

    @Mock
    private ApiKeyPersistencePort persistence;
    @Mock
    private UserProfilePersistencePort profiles;
    @Mock
    private IdentityProviderRolePort identityProvider;
    @Mock
    private DcisEventPort events;

    private ApiKeyService service;
    private UserProfile judge;
    private ApiKeySecret secret;

    @BeforeEach
    void setUp() {
        service = new ApiKeyService(persistence, profiles, identityProvider, new SecureRandom(), CLOCK,
                ApiKeyService.DEFAULT_ROLE_CHECK_INTERVAL, events);
        judge = UserProfile.newFor(ISSUER, SUBJECT, "syn-judge", "SYN Judge", null,
                Set.of(UserRole.HANDLER, UserRole.JUDGE), CLOCK).toBuilder()
                .rolesVerified(NOW_UTC.minusHours(1)).build();
        secret = ApiKeySecret.generate(new SecureRandom());
        when(persistence.findByPrefix(secret.prefix()))
                .thenReturn(List.of(ApiKey.issue(judge.getId(), secret, ApiKeyDigest.sha256(), "SYN",
                        EnumSet.allOf(UserRole.class), NOW_UTC.plusDays(1), CLOCK)));
    }

    @Test
    void aJudgeRoleRevokedAtTheIdentityProviderHandsTheArbitrationsOver() {
        when(profiles.findById(judge.getId())).thenReturn(Optional.of(judge));
        when(identityProvider.activeRoles(SUBJECT)).thenReturn(Optional.of(Set.of(UserRole.HANDLER)));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));

        assertThat(service.authenticate(secret.value())).hasValueSatisfying(result ->
                assertThat(result.roles()).containsExactly(UserRole.HANDLER));

        verify(events).publish(new JudgeRoleLost(judge.getId()));
    }

    @Test
    void otherRevokedRolesPublishNoEvent() {
        UserProfile commander = judge.toBuilder().roles(Set.of(UserRole.HANDLER, UserRole.COMMANDER)).build();
        when(profiles.findById(judge.getId())).thenReturn(Optional.of(commander));
        when(identityProvider.activeRoles(SUBJECT)).thenReturn(Optional.of(Set.of(UserRole.HANDLER)));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));

        assertThat(service.authenticate(secret.value())).isPresent();

        verify(events, never()).publish(any());
    }

    @Test
    void aDeactivationDuringTheCheckRefusesTheKeyAndIsNotUndone() {
        when(profiles.findById(judge.getId()))
                .thenReturn(Optional.of(judge))
                .thenReturn(Optional.of(judge.toBuilder().deleted(NOW_UTC).build()));
        when(identityProvider.activeRoles(SUBJECT)).thenReturn(Optional.of(Set.of(UserRole.HANDLER)));

        assertThat(service.authenticate(secret.value())).isEmpty();

        verify(profiles, never()).save(any(), any());
        verify(events, never()).publish(any());
    }

    @Test
    void theChangeIsBuiltOnTheCurrentStateOfTheProfile() {
        UserProfile renamed = judge.toBuilder().name("SYN Judge renamed").build();
        when(profiles.findById(judge.getId())).thenReturn(Optional.of(judge)).thenReturn(Optional.of(renamed));
        when(identityProvider.activeRoles(SUBJECT)).thenReturn(Optional.of(Set.of(UserRole.HANDLER)));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));

        assertThat(service.authenticate(secret.value())).isPresent();

        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        verify(profiles).save(saved.capture(), any());
        assertThat(saved.getValue().getName()).isEqualTo("SYN Judge renamed");
        assertThat(saved.getValue().getRoles()).containsExactly(UserRole.HANDLER);
        assertThat(saved.getValue().getRolesVerified()).isEqualTo(NOW_UTC);
    }

    @Test
    void aJudgeRoleRemovedMeanwhileByAManagerPublishesNoSecondEvent() {
        UserProfile withoutJudge = judge.toBuilder().roles(Set.of(UserRole.HANDLER)).build();
        when(profiles.findById(judge.getId())).thenReturn(Optional.of(judge)).thenReturn(Optional.of(withoutJudge));
        when(identityProvider.activeRoles(SUBJECT)).thenReturn(Optional.of(Set.of(UserRole.HANDLER,
                UserRole.COMMANDER)));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));

        assertThat(service.authenticate(secret.value())).isPresent();

        verify(events, never()).publish(any());
    }
}
