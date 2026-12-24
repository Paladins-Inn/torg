/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The time zone of the user profiles (ADR-044, ADR-056): a web login creates the profile in the zone of the browser, a
 * bearer token in UTC, and the owner changes the zone. All names are synthetic.
 */
@ExtendWith(MockitoExtension.class)
class UserProfileTimeZoneServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:15:30Z"), ZoneOffset.UTC);
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Mock
    private UserProfilePersistencePort persistence;
    @Mock
    private IdentityProviderRolePort identityProvider;
    @Mock
    private HistoryPersistencePort historyPersistence;
    @Mock
    private CatalogReferencePort catalog;

    private UserProfileService service;

    @BeforeEach
    void setUp() {
        service = new UserProfileService(persistence, identityProvider, new UserProfilePolicy(),
                new HistoryService(historyPersistence, (key, arguments) -> key, CLOCK), CLOCK, catalog);
    }

    private UserProfile created(final LoginIdentity identity, final boolean web) {
        when(persistence.findByIdentity(ISSUER, identity.subject())).thenReturn(Optional.empty());
        when(persistence.findByUserName(identity.userName())).thenReturn(Optional.empty());
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));
        if (web) {
            service.signIn(identity);
        } else {
            service.signInWithBearerToken(identity);
        }
        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        verify(persistence).save(saved.capture(), any());
        return saved.getValue();
    }

    @Test
    void aWebLoginCreatesTheProfileInTheZoneOfTheBrowser() {
        UserProfile profile = created(new LoginIdentity(ISSUER, "sub-syn", "syn-user", null, null,
                Set.of("HANDLER"), "Europe/Berlin"), true);

        assertThat(profile.getTimeZone()).isEqualTo("Europe/Berlin");
    }

    @Test
    void aWebLoginWithoutKnownZoneCreatesTheProfileInUtc() {
        UserProfile profile = created(new LoginIdentity(ISSUER, "sub-syn", "syn-user", null, null,
                Set.of("HANDLER")), true);

        assertThat(profile.getTimeZone()).isEqualTo("UTC");
    }

    @Test
    void aBearerTokenCreatesTheProfileInUtc() {
        UserProfile profile = created(new LoginIdentity(ISSUER, "sub-syn", "syn-user", null, null,
                Set.of("HANDLER")), false);

        assertThat(profile.getTimeZone()).isEqualTo("UTC");
    }

    @Test
    void theOwnerChangesTheTimeZone() {
        UserProfile stored = storedProfile();
        when(persistence.findAllById(any())).thenReturn(List.of());
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        UserProfile changed = service.update(stored.getId(), new UserProfileChanges(3, "SYN User", false, Set.of(),
                "Asia/Tokyo"), null, owner(stored));

        assertThat(changed.getTimeZone()).isEqualTo("Asia/Tokyo");
    }

    @Test
    void changesWithoutTimeZoneKeepTheStoredZone() {
        UserProfile stored = storedProfile();
        when(persistence.findAllById(any())).thenReturn(List.of());
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        UserProfile changed = service.update(stored.getId(), new UserProfileChanges(3, "SYN User", true, Set.of()),
                null, owner(stored));

        assertThat(changed.getTimeZone()).isEqualTo("Europe/Berlin");
        assertThat(new UserProfileChanges(1, "n", true, null).timeZone()).isNull();
    }

    @Test
    void anUnknownTimeZoneIsRejected() {
        UserProfile stored = storedProfile();
        when(persistence.findAllById(any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.update(stored.getId(), new UserProfileChanges(3, "SYN User", false,
                Set.of(), "Mars/Base"), null, owner(stored)))
                .isInstanceOfSatisfying(InvalidUserProfileException.class, invalid ->
                        assertThat(invalid.violationCodes())
                                .contains(Violation.of("timeZone", Violation.TIME_ZONE)));
    }

    @Test
    void anIdentityWithoutZoneLeavesItUnknown() {
        assertThat(new LoginIdentity(ISSUER, "s", "u", null, null, null).timeZone()).isNull();
    }

    private UserProfile storedProfile() {
        UserProfile profile = UserProfile.newFor(ISSUER, "sub-syn", "syn-user", "SYN User", null,
                Set.of(UserRole.HANDLER), "Europe/Berlin", CLOCK).toBuilder().version(3).build();
        when(persistence.findById(profile.getId())).thenReturn(Optional.of(profile));
        return profile;
    }

    private static OperativeCaller owner(final UserProfile profile) {
        return new OperativeCaller(profile.getUserName(), Set.of("HANDLER"), ISSUER, profile.getSubject(),
                profile.getId());
    }
}
