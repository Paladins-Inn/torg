/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A bearer token never brings back a role that was revoked after its issue (ADR-064): only a token that is newer than
 * the last change of the profile synchronizes it, and an older token has the roles that the profile still holds. All
 * data is synthetic.
 */
class BearerTokenRolesTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final UUID ID = UUID.fromString("0b000000-0000-4000-8000-000000000001");
    private static final Instant CHANGED = MovingClock.START;

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private UserProfileService service;

    @BeforeEach
    void setUp() {
        service = new UserProfileService(profiles, mock(ProfileHistoryPersistencePort.class),
                mock(IdentityProviderRolePort.class), new UserProfilePolicy(new ProfileExtensions(List.of())),
                new ProfileAccess(Fixtures.policy()), List.of(), clock, UUID::randomUUID);
        UserProfile stored = UserProfile.newFor(ID, new UserProfile.Identity(ISSUER, "sub"), "syn", null, null,
                Set.of(Fixtures.CHIEF, Fixtures.EDITOR_A), null, clock).toBuilder().version(4L).build();
        when(profiles.findByIdentity(ISSUER, "sub")).thenReturn(Optional.of(stored));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));
    }

    private static LoginIdentity token(final Instant issuedAt, final String... roles) {
        return new LoginIdentity(ISSUER, "sub", "syn-other", null, null, Set.of(roles), null, issuedAt);
    }

    @Test
    void anOlderTokenChangesNothingAndHasTheRolesThatTheProfileStillHolds() {
        for (Instant issuedAt : new Instant[] {null, CHANGED.minusSeconds(30), CHANGED.plusSeconds(60)}) {
            SignedIn signedIn = service.signInWithBearerToken(token(issuedAt, Fixtures.ADMIN, Fixtures.CHIEF));

            assertThat(signedIn.roles()).as("issued at %s", issuedAt).containsExactly(Fixtures.CHIEF);
            assertThat(signedIn.active()).isTrue();
        }
        verify(profiles, never()).save(any(), any());
    }

    @Test
    void aNewerTokenSynchronizesTheProfileBecauseTheIdentityProviderLeads() {
        SignedIn signedIn = service.signInWithBearerToken(token(CHANGED.plusSeconds(61), Fixtures.ADMIN));

        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        verify(profiles).save(saved.capture(), any());
        assertThat(saved.getValue().getRoles()).containsExactly(Fixtures.ADMIN);
        assertThat(saved.getValue().getUserName()).isEqualTo("syn-other");
        assertThat(signedIn.roles()).containsExactly(Fixtures.ADMIN);
    }

    @Test
    void theWebLoginAlwaysSynchronizesTheProfile() {
        SignedIn signedIn = service.signIn(token(null, Fixtures.ADMIN));

        assertThat(signedIn.roles()).containsExactly(Fixtures.ADMIN);
        verify(profiles).save(any(), any());
    }
}
