/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.TEXTS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A login of the web UI brings fresh roles from the identity provider, so it records the role check of the API keys
 * (ADR-061): after the sync of the roles, which clears the time of the check. A login with a bearer token of the REST
 * API records nothing. All data is synthetic.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserProfileServiceLoginRoleCheckTest {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    @Mock
    private UserProfilePersistencePort persistence;
    @Mock
    private IdentityProviderRolePort identityProvider;
    @Mock
    private HistoryPersistencePort historyPersistence;
    @Mock
    private CatalogReferencePort catalog;

    private UserProfileService service;
    private UserProfile stored;

    @BeforeEach
    void setUp() {
        service = new UserProfileService(persistence, identityProvider, new UserProfilePolicy(),
                new HistoryService(historyPersistence, TEXTS, CLOCK), CLOCK, catalog,
                new ArbitrationFixtures.RecordingEvents());
        stored = UserProfile.newFor(ISSUER, "sub-syn-login", "syn-login", "SYN Login", null,
                EnumSet.of(UserRole.HANDLER), CLOCK).toBuilder().version(1).build();
        when(persistence.save(any(), any())).thenAnswer(call -> call.getArgument(0));
        when(persistence.findByUserName(any())).thenReturn(Optional.empty());
    }

    private static LoginIdentity identity(final String... roles) {
        return new LoginIdentity(ISSUER, "sub-syn-login", "syn-login", "SYN Login", null, Set.of(roles));
    }

    @Test
    void aWebLoginWithChangedRolesRecordsTheCheckAfterTheSync() {
        when(persistence.findByIdentity(ISSUER, "sub-syn-login")).thenReturn(Optional.of(stored));

        service.signIn(identity("HANDLER", "COMMANDER"));

        InOrder order = inOrder(persistence);
        order.verify(persistence).save(any(), any());
        order.verify(persistence).recordRolesVerified(stored.getId(), NOW);
    }

    @Test
    void aWebLoginWithUnchangedRolesRecordsTheCheck() {
        when(persistence.findByIdentity(ISSUER, "sub-syn-login")).thenReturn(Optional.of(stored));

        service.signIn(identity("HANDLER"));

        verify(persistence, never()).save(any(), any());
        verify(persistence).recordRolesVerified(stored.getId(), NOW);
    }

    @Test
    void theFirstWebLoginRecordsTheCheckOfTheNewProfile() {
        when(persistence.findByIdentity(ISSUER, "sub-syn-login")).thenReturn(Optional.empty());

        UUID profile = service.signIn(identity("HANDLER")).profileId();

        verify(persistence).recordRolesVerified(profile, NOW);
    }

    @Test
    void aBearerTokenLoginRecordsNoCheck() {
        when(persistence.findByIdentity(ISSUER, "sub-syn-login")).thenReturn(Optional.of(stored));

        service.signInWithBearerToken(identity("HANDLER", "COMMANDER"));

        verify(persistence, never()).recordRolesVerified(any(), any());
    }
}
