/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyChange;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidApiKeyException;
import de.paladinsinn.torg.core.security.application.port.in.IssuedApiKey;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.ApiKeyFormat;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The use cases of the API keys (ADR-061, ADR-064): who creates, changes, lists, and revokes keys; the rules of the
 * details; the authentication with effective roles; and the role check at Keycloak, fail closed. Adapted from the DCIS
 * tests {@code ApiKeyServiceTest} and {@code ApiKeyServiceRoleSyncTest}; judge events and keys without expiry are not
 * part of the shared function. All data is synthetic.
 */
class ApiKeyServiceTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final UUID OWN_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final SecurityCaller OWNER = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of());
    private static final SecurityCaller ADMIN = new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-admin",
            Set.of(Fixtures.ADMIN));
    private static final SecurityCaller OWN_ADMIN = new SecurityCaller(OWN_ID, ISSUER, "sub-own",
            Set.of(Fixtures.ADMIN));
    private static final SecurityCaller STRANGER = new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-x", Set.of());
    private static final ApiKeyFormat FORMAT = new ApiKeyFormat("codex_");
    private static final SecretDigest DIGEST = new HmacSecretDigest(Map.of("k1", Fixtures.KEY), "k1",
            HmacSecretDigest.API_KEY_CONTEXT);

    private final MovingClock clock = new MovingClock();
    private final ApiKeyPersistencePort persistence = mock(ApiKeyPersistencePort.class);
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final IdentityProviderRolePort idp = mock(IdentityProviderRolePort.class);
    private ApiKeyService service;
    private UserProfile profile;

    @BeforeEach
    void setUp() {
        service = ApiKeyService.builder().persistence(persistence).profiles(profiles).identityProvider(idp)
                .access(new ProfileAccess(Fixtures.policy())).format(FORMAT).digest(DIGEST)
                .lifetime(new ApiKeyLifetime(Period.ofYears(2), Period.ofMonths(3), Set.of(Fixtures.ADMIN)))
                .roleCheckInterval(Duration.ofMinutes(15)).random(new SecureRandom()).clock(clock)
                .ids(UUID::randomUUID).build();
        profile = UserProfile.newFor(OWN_ID, new UserProfile.Identity(ISSUER, "sub-own"), "syn-own", null, null,
                Set.of(Fixtures.ADMIN, Fixtures.EDITOR_A), null, clock).toBuilder().version(1L).build();
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));
        when(persistence.create(any(), any())).thenAnswer(call -> call.getArgument(0));
        when(persistence.update(any(), any())).thenAnswer(call -> Optional.of(call.getArgument(0)));
        when(profiles.lockAndReadRoles(any(), any())).thenReturn(Fixtures.EVERY_ROLE);
    }

    private static Instant days(final int days) {
        return MovingClock.START.plus(Duration.ofDays(days));
    }

    private IssuedApiKey issued(final Set<String> roles) {
        IssuedApiKey issued = service.create(OWN_ID, new ApiKeyDetails(" syn tool ", roles, days(30)), OWNER);
        when(persistence.findById(issued.key().getId())).thenReturn(Optional.of(issued.key()));
        when(persistence.findByPrefix(issued.key().getPrefix())).thenReturn(List.of(issued.key()));
        return issued;
    }

    // ---- create, list, revoke ----

    @Test
    void theOwnerCreatesAKeyAndSeesTheSecretOnce() {
        IssuedApiKey issued = issued(Set.of(Fixtures.EDITOR_A));

        assertThat(issued.secret()).startsWith(issued.key().getPrefix()).startsWith("codex_");
        assertThat(issued.key().getDescription()).isEqualTo("syn tool");
        ArgumentCaptor<ProfileHistoryEvent> event = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(persistence).create(any(), event.capture());
        assertThat(event.getValue().type()).isEqualTo(ProfileHistoryType.API_KEY_CREATED);
        assertThat(event.getValue().data()).contains(issued.key().getPrefix()).doesNotContain(issued.secret());
        assertThat(service.lifetime().standard()).isEqualTo(Period.ofYears(2));
    }

    @Test
    void onlyTheOwnerOfAnActiveProfileCreatesKeys() {
        ApiKeyDetails details = new ApiKeyDetails("d", Set.of(), days(1));
        assertThatThrownBy(() -> service.create(OWN_ID, details, ADMIN))
                .isInstanceOf(ProfileAccessDeniedException.class);
        when(profiles.findById(OWN_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.create(OWN_ID, details, OWNER)).isInstanceOf(ProfileNotFoundException.class);
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile.lock(clock)));
        assertThatThrownBy(() -> service.create(OWN_ID, details, OWNER))
                .isInstanceOf(ProfileAccessDeniedException.class);
    }

    @Test
    void theDetailsFollowTheRules() {
        assertViolations(new ApiKeyDetails(null, Set.of("chief-editor"), null), Violation.REQUIRED,
                Violation.ROLE_NOT_HELD, Violation.REQUIRED);
        assertViolations(new ApiKeyDetails("x".repeat(201), Set.of(), MovingClock.START), Violation.LENGTH,
                Violation.EXPIRY_PAST);
        assertViolations(new ApiKeyDetails("d", Set.of(Fixtures.ADMIN), days(100)), Violation.EXPIRY_TOO_LATE);
        assertViolations(new ApiKeyDetails("d", Set.of(Fixtures.EDITOR_A), days(800)), Violation.EXPIRY_TOO_LATE);
    }

    private void assertViolations(final ApiKeyDetails details, final String... codes) {
        assertThatThrownBy(() -> service.create(OWN_ID, details, OWNER))
                .isInstanceOfSatisfying(InvalidApiKeyException.class,
                        e -> assertThat(e.getViolations()).extracting(Violation::code).containsExactly(codes));
    }

    @Test
    void theOwnerAndTheAdminListAndRevokeKeys() {
        IssuedApiKey issued = issued(Set.of());
        when(persistence.findByOwner(OWN_ID)).thenReturn(List.of(issued.key()));

        assertThat(service.list(OWN_ID, OWNER)).containsExactly(issued.key());
        assertThat(service.get(OWN_ID, issued.key().getId(), ADMIN)).isEqualTo(issued.key());
        assertThatThrownBy(() -> service.list(OWN_ID, STRANGER)).isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> service.get(UUID.randomUUID(), issued.key().getId(), ADMIN))
                .as("a key of another profile counts as missing").isInstanceOf(ApiKeyNotFoundException.class);

        service.revoke(OWN_ID, issued.key().getId(), ADMIN);
        ArgumentCaptor<ProfileHistoryEvent> event = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(persistence).delete(eq(issued.key()), event.capture());
        assertThat(event.getValue().type()).isEqualTo(ProfileHistoryType.API_KEY_REVOKED);
    }

    // ---- update ----

    @Test
    void theOwnerChangesTheDetailsAndTheAdminTheRateLimit() {
        IssuedApiKey issued = issued(Set.of());
        UUID keyId = issued.key().getId();

        ApiKey changed = service.update(OWN_ID, keyId, new ApiKeyChange(new ApiKeyDetails("new",
                Set.of(Fixtures.EDITOR_A), days(60)), null), OWNER);
        assertThat(changed.getRoles()).containsExactly(Fixtures.EDITOR_A);
        ApiKey limited = service.update(OWN_ID, keyId, new ApiKeyChange(null, 10), ADMIN);
        assertThat(limited.getRateLimit()).isEqualTo(10);
        ApiKey both = service.update(OWN_ID, keyId, new ApiKeyChange(new ApiKeyDetails("both", Set.of(), days(5)),
                ApiKey.UNLIMITED), OWN_ADMIN);
        assertThat(both.isRateLimited()).isFalse();
        ArgumentCaptor<ProfileHistoryEvent> events = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(persistence, org.mockito.Mockito.times(3)).update(any(), events.capture());
        assertThat(events.getAllValues()).extracting(ProfileHistoryEvent::data)
                .anySatisfy(data -> assertThat(data).contains("rate limit: 10/min"))
                .anySatisfy(data -> assertThat(data).contains("rate limit: unlimited"));
    }

    @Test
    void invalidAndForbiddenChangesAreRefused() {
        IssuedApiKey issued = issued(Set.of());
        UUID keyId = issued.key().getId();
        assertThatIllegalArgumentException().isThrownBy(() -> service.update(OWN_ID, keyId, null, OWNER));
        assertThatIllegalArgumentException().isThrownBy(() -> service.update(OWN_ID, keyId,
                new ApiKeyChange(null, null), OWNER));
        assertThatThrownBy(() -> service.update(OWN_ID, keyId, new ApiKeyChange(new ApiKeyDetails("d", Set.of(),
                days(1)), null), ADMIN)).isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(OWN_ID, keyId, new ApiKeyChange(null, 5), OWNER))
                .isInstanceOf(ProfileAccessDeniedException.class);
        for (int limit : new int[]{0, ApiKey.MAX_RATE_LIMIT + 1}) {
            assertThatThrownBy(() -> service.update(OWN_ID, keyId, new ApiKeyChange(null, limit), ADMIN))
                    .isInstanceOf(InvalidApiKeyException.class);
        }
        assertThatThrownBy(() -> service.update(OWN_ID, keyId, new ApiKeyChange(new ApiKeyDetails("", Set.of(),
                days(1)), null), OWNER)).isInstanceOf(InvalidApiKeyException.class);
        org.mockito.Mockito.doReturn(Optional.empty()).when(persistence).update(any(), any());
        assertThatThrownBy(() -> service.update(OWN_ID, keyId, new ApiKeyChange(null, 5), ADMIN))
                .as("revoked meanwhile").isInstanceOf(ApiKeyNotFoundException.class);
    }

    // ---- authenticate ----

    @Test
    void aValidKeySignsInWithTheRolesTheOwnerStillHolds() {
        IssuedApiKey issued = issued(Set.of(Fixtures.ADMIN, Fixtures.EDITOR_A));
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile.withRoles(Set.of(Fixtures.EDITOR_A), clock)
                .withRolesVerified(MovingClock.START)));

        Optional<ApiKeySignIn> signIn = service.authenticate(issued.secret());

        assertThat(signIn).isPresent();
        assertThat(signIn.get().roles()).containsExactly(Fixtures.EDITOR_A);
        assertThat(signIn.get().profileId()).isEqualTo(OWN_ID);
        verify(persistence).recordUse(issued.key().getId(), MovingClock.START);
        verify(idp, never()).activeRoles(anyString());

        when(persistence.findByPrefix(issued.key().getPrefix()))
                .thenReturn(List.of(issued.key().usedAt(MovingClock.START)));
        assertThat(service.authenticate(issued.secret())).isPresent();
        verify(persistence).recordUse(any(), any());
    }

    @Test
    void malformedUnknownExpiredAndInactiveKeysAreRefused() {
        IssuedApiKey issued = issued(Set.of());
        assertThat(service.authenticate(null)).isEmpty();
        assertThat(service.authenticate("Bearer x")).isEmpty();
        assertThat(service.authenticate(FORMAT.generate(new SecureRandom()).value())).isEmpty();

        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile.lock(clock)));
        assertThat(service.authenticate(issued.secret())).isEmpty();
        when(profiles.findById(OWN_ID)).thenReturn(Optional.empty());
        assertThat(service.authenticate(issued.secret())).isEmpty();

        clock.advance(Duration.ofDays(30));
        assertThat(service.authenticate(issued.secret())).isEmpty();
    }

    @Test
    void staleRolesAreCheckedAtKeycloakAndFailClosed() {
        IssuedApiKey issued = issued(Set.of(Fixtures.EDITOR_A));
        when(idp.activeRoles("sub-own")).thenThrow(new IdentityProviderUnavailableException("down", null));
        assertThat(service.authenticate(issued.secret())).as("never verified, Keycloak down").isEmpty();

        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile.withRolesVerified(
                MovingClock.START.minus(Duration.ofMinutes(15)))));
        org.mockito.Mockito.reset(idp);
        when(idp.activeRoles("sub-own")).thenReturn(Optional.empty());
        assertThat(service.authenticate(issued.secret())).as("disabled account").isEmpty();
    }

    @Test
    void unchangedRolesRecordTheCheck() {
        IssuedApiKey issued = issued(Set.of(Fixtures.EDITOR_A));
        when(idp.activeRoles("sub-own")).thenReturn(Optional.of(Set.of(Fixtures.ADMIN, Fixtures.EDITOR_A, "x")));

        assertThat(service.authenticate(issued.secret())).isPresent();
        verify(profiles).recordRolesVerified(OWN_ID, MovingClock.START);
        verify(profiles, never()).save(any(), any());
    }

    @Test
    void changedRolesAreStoredOnTheCurrentProfile() {
        IssuedApiKey issued = issued(Set.of(Fixtures.EDITOR_A));
        when(idp.activeRoles("sub-own")).thenReturn(Optional.of(Set.of(Fixtures.CHIEF)));

        Optional<ApiKeySignIn> signIn = service.authenticate(issued.secret());

        assertThat(signIn).isPresent();
        assertThat(signIn.get().roles()).as("the owner lost the role of the key").isEmpty();
        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        ArgumentCaptor<ProfileHistoryEvent> event = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(profiles).save(saved.capture(), event.capture());
        assertThat(saved.getValue().getRoles()).containsExactly(Fixtures.CHIEF);
        assertThat(saved.getValue().getRolesVerified()).isEqualTo(MovingClock.START);
        assertThat(event.getValue().type()).isEqualTo(ProfileHistoryType.ROLES_SYNCHRONIZED);
        assertThat(event.getValue().data()).contains("granted: chief-editor", "revoked: admin, editors/SYN-A");
    }

    @Test
    void aProfileLockedDuringTheCheckIsRefused() {
        IssuedApiKey issued = issued(Set.of(Fixtures.EDITOR_A));
        when(idp.activeRoles("sub-own")).thenReturn(Optional.of(Set.of()));
        when(profiles.findById(OWN_ID)).thenReturn(Optional.of(profile), Optional.of(profile.lock(clock)));

        assertThat(service.authenticate(issued.secret())).isEmpty();
        verify(profiles, never()).save(any(), any());
    }
}
