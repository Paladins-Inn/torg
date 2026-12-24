/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeyChange;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.dcis.application.port.in.InvalidApiKeyException;
import de.paladinsinn.torg.dcis.application.port.in.IssuedApiKey;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.dcis.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.ApiKey;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyDigest;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyLifetime;
import de.paladinsinn.torg.dcis.domain.model.ApiKeySecret;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The use cases of the API keys (ADR-061): only the owner manages the keys, the secret leaves the service once, and the
 * authentication refuses malformed, unknown, revoked, and expired keys and the keys of deactivated profiles. All data
 * is synthetic.
 */
@ExtendWith(MockitoExtension.class)
class ApiKeyServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final OffsetDateTime NOW_UTC = OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final ApiKeyDigest SHA = ApiKeyDigest.sha256();
    private static final Set<UserRole> OWNER_ROLES = Set.of(UserRole.HANDLER, UserRole.COMMANDER);
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Mock
    private ApiKeyPersistencePort persistence;
    @Mock
    private UserProfilePersistencePort profiles;
    @Mock
    private IdentityProviderRolePort identityProvider;

    private ApiKeyService service;
    private UserProfile owner;
    private OperativeCaller ownerCaller;

    @BeforeEach
    void setUp() {
        service = new ApiKeyService(persistence, profiles, identityProvider, new SecureRandom(), CLOCK,
                ApiKeyService.DEFAULT_ROLE_CHECK_INTERVAL);
        // The roles were checked a minute ago: recent enough, so no test calls the identity provider by accident.
        owner = UserProfile.newFor(ISSUER, "sub-syn-owner", "syn-owner", "SYN Owner", null,
                Set.of(UserRole.HANDLER, UserRole.COMMANDER), CLOCK).toBuilder()
                .rolesVerified(NOW_UTC.minusMinutes(1)).build();
        ownerCaller = new OperativeCaller("syn-owner", Set.of("HANDLER"), owner.getId());
    }

    /** A key with the roles of the owner; without an expiry, a key of the first version. */
    private static ApiKey issue(final UUID profile, final ApiKeySecret secret, final OffsetDateTime expires) {
        return ApiKey.issue(profile, secret, SHA, "SYN", OWNER_ROLES, expires, CLOCK);
    }

    private static ApiKeyDetails details(final String description, final OffsetDateTime expires) {
        return new ApiKeyDetails(description, OWNER_ROLES, expires);
    }

    private static OperativeCaller admin() {
        return new OperativeCaller("syn-admin", Set.of("ADMIN"), UUID.randomUUID());
    }

    @Test
    void theOwnerListsTheKeysOfTheProfile() {
        ApiKey key = issue(owner.getId(), ApiKeySecret.generate(new SecureRandom()), null);
        when(persistence.findByOwner(owner.getId())).thenReturn(List.of(key));

        assertThat(service.list(owner.getId(), ownerCaller)).containsExactly(key);
    }

    @Test
    void judgesAndAdminsListTheKeysOfEveryProfileOthersDoNot() {
        when(persistence.findByOwner(owner.getId())).thenReturn(List.of());

        assertThat(service.list(owner.getId(), admin())).isEmpty();
        assertThat(service.list(owner.getId(), new OperativeCaller("syn-judge", Set.of("JUDGE"), UUID.randomUUID())))
                .isEmpty();
        assertThatThrownBy(() -> service.list(owner.getId(),
                new OperativeCaller("syn-orga", Set.of("ORGA", "HANDLER"), UUID.randomUUID())))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.list(owner.getId(), OperativeCaller.anonymous()))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.list(owner.getId(), new OperativeCaller("", Set.of("ADMIN"))))
                .as("an anonymous caller never counts as admin").isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void anAdminRevokesTheKeyOfAnotherProfile() {
        ApiKey key = issue(owner.getId(), ApiKeySecret.generate(new SecureRandom()), null);
        when(persistence.findById(key.getId())).thenReturn(Optional.of(key));
        OperativeCaller admin = admin();

        service.revoke(owner.getId(), key.getId(), admin);

        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).delete(org.mockito.ArgumentMatchers.eq(key), entry.capture());
        assertThat(entry.getValue().getCreator()).isEqualTo(admin.profileId());
    }

    @Test
    void theOwnerCreatesAKeyAndGetsTheSecretOnce() {
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(persistence.create(any(), any())).thenAnswer(call -> call.getArgument(0));

        IssuedApiKey issued = service.create(owner.getId(),
                new ApiKeyDetails("  SYN build server  ", Set.of(UserRole.COMMANDER), NOW_UTC.plusDays(7)),
                ownerCaller);

        ApiKey key = issued.key();
        assertThat(issued.secret()).startsWith(key.getPrefix());
        assertThat(key.getSecretHash()).isEqualTo(new ApiKeySecret(issued.secret()).hash());
        assertThat(key.getDescription()).isEqualTo("SYN build server");
        assertThat(key.getRoles()).containsExactly(UserRole.COMMANDER);
        assertThat(key.getRateLimit()).isEqualTo(ApiKey.UNLIMITED);
        assertThat(key.getExpires()).isEqualTo(NOW_UTC.plusDays(7));
        assertThat(key.getOwnerProfileId()).isEqualTo(owner.getId());
        assertThat(issued.toString()).doesNotContain(issued.secret()).contains("REDACTED");

        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).create(any(), entry.capture());
        assertThat(entry.getValue().getOwnerType()).isEqualTo(HistoryOwnerType.USER_PROFILE);
        assertThat(entry.getValue().getOwnerId()).isEqualTo(owner.getId());
        assertThat(entry.getValue().getType()).isEqualTo(HistoryType.PRIVATE);
        assertThat(entry.getValue().getData()).isEqualTo("Created API key " + key.getPrefix())
                .doesNotContain(issued.secret());
    }

    @Test
    void aKeyWithoutRolesIsValid() {
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(persistence.create(any(), any())).thenAnswer(call -> call.getArgument(0));

        assertThat(service.create(owner.getId(), new ApiKeyDetails("SYN", null, NOW_UTC.plusDays(1)), ownerCaller)
                .key().getRoles()).isEmpty();
    }

    @Test
    void anInvalidDescriptionAMissingOrPastExpiryAndRolesNotHeldAreRejected() {
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.create(owner.getId(),
                new ApiKeyDetails("  ", Set.of(UserRole.JUDGE, UserRole.ADMIN, UserRole.HANDLER), NOW_UTC),
                ownerCaller))
                .isInstanceOfSatisfying(InvalidApiKeyException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("description", Violation.REQUIRED),
                                Violation.of("roles", UserProfilePolicy.ROLE_NOT_HELD, "JUDGE"),
                                Violation.of("roles", UserProfilePolicy.ROLE_NOT_HELD, "ADMIN"),
                                Violation.of("expires", ApiKeyService.EXPIRY_PAST)));
        assertThatThrownBy(() -> service.create(owner.getId(), details(null, NOW_UTC.minusDays(1)), ownerCaller))
                .isInstanceOf(InvalidApiKeyException.class);
        assertThatThrownBy(() -> service.create(owner.getId(), details("SYN", null), ownerCaller))
                .isInstanceOfSatisfying(InvalidApiKeyException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("expires", Violation.REQUIRED)));
        assertThatThrownBy(() -> service.create(owner.getId(),
                details("x".repeat(ApiKey.MAX_DESCRIPTION_LENGTH + 1), NOW_UTC.plusDays(1)), ownerCaller))
                .isInstanceOfSatisfying(InvalidApiKeyException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("description", Violation.LENGTH, 1, ApiKey.MAX_DESCRIPTION_LENGTH)));
        verify(persistence, never()).create(any(), any());
    }

    @Test
    void theExpiryLiesWithinTheMaximumLifetimeOfTheRoles() {
        UserProfile orga = owner.withRoles(Set.of(UserRole.HANDLER, UserRole.ORGA), CLOCK);
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(orga));
        when(persistence.create(any(), any())).thenAnswer(call -> call.getArgument(0));

        // Two years for a key without a privileged role, three months for a key with one.
        assertThat(service.create(owner.getId(), new ApiKeyDetails("SYN", Set.of(UserRole.HANDLER),
                NOW_UTC.plusYears(2)), ownerCaller).key().getExpires()).isEqualTo(NOW_UTC.plusYears(2));
        assertThat(service.create(owner.getId(), new ApiKeyDetails("SYN", Set.of(UserRole.ORGA),
                NOW_UTC.plusMonths(3)), ownerCaller).key().getExpires()).isEqualTo(NOW_UTC.plusMonths(3));
        assertThatThrownBy(() -> service.create(owner.getId(), new ApiKeyDetails("SYN", Set.of(UserRole.HANDLER),
                NOW_UTC.plusYears(2).plusSeconds(1)), ownerCaller))
                .isInstanceOfSatisfying(InvalidApiKeyException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(Violation.of("expires",
                                ApiKeyService.EXPIRY_TOO_LATE, ApiKeyLifetime.DEFAULT_STANDARD)));
        assertThatThrownBy(() -> service.create(owner.getId(), new ApiKeyDetails("SYN",
                Set.of(UserRole.HANDLER, UserRole.ORGA), NOW_UTC.plusMonths(3).plusSeconds(1)), ownerCaller))
                .isInstanceOfSatisfying(InvalidApiKeyException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(Violation.of("expires",
                                ApiKeyService.EXPIRY_TOO_LATE, ApiKeyLifetime.DEFAULT_PRIVILEGED)));
    }

    @Test
    void theConfiguredLifetimesApply() {
        ApiKeyLifetime lifetime = new ApiKeyLifetime(java.time.Period.ofDays(10), java.time.Period.ofDays(1));
        ApiKeyService configured = new ApiKeyService(persistence, profiles, identityProvider, new SecureRandom(),
                CLOCK, ApiKeyService.DEFAULT_ROLE_CHECK_INTERVAL, DcisEventPort.NONE, lifetime, SHA);
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));

        assertThat(configured.lifetime()).isEqualTo(lifetime);
        assertThat(service.lifetime()).isEqualTo(ApiKeyLifetime.DEFAULT);
        assertThatThrownBy(() -> configured.create(owner.getId(), details("SYN", NOW_UTC.plusDays(11)), ownerCaller))
                .isInstanceOf(InvalidApiKeyException.class);
    }

    @Test
    void onlyTheOwnerOfAnActiveProfileCreatesAKey() {
        assertThatThrownBy(() -> service.create(owner.getId(), details("SYN", null), admin()))
                .isInstanceOf(OperativeAccessDeniedException.class);

        when(profiles.findById(owner.getId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.create(owner.getId(), details("SYN", null), ownerCaller))
                .isInstanceOf(UserProfileNotFoundException.class);

        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner.delete(CLOCK)));
        assertThatThrownBy(() -> service.create(owner.getId(), details("SYN", null), ownerCaller))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).create(any(), any());
    }

    @Test
    void theOwnerRevokesAKey() {
        ApiKey key = issue(owner.getId(), ApiKeySecret.generate(new SecureRandom()), null);
        when(persistence.findById(key.getId())).thenReturn(Optional.of(key));

        service.revoke(owner.getId(), key.getId(), ownerCaller);

        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).delete(org.mockito.ArgumentMatchers.eq(key), entry.capture());
        assertThat(entry.getValue().getData()).isEqualTo("Revoked API key " + key.getPrefix());
        assertThat(entry.getValue().getType()).isEqualTo(HistoryType.PRIVATE);
    }

    @Test
    void aKeyOfAnotherProfileOrAnUnknownKeyIsNotFoundAndAnOrgaMayNotRevoke() {
        ApiKey foreign = issue(UUID.randomUUID(), ApiKeySecret.generate(new SecureRandom()), null);
        when(persistence.findById(foreign.getId())).thenReturn(Optional.of(foreign));
        UUID unknown = UUID.randomUUID();
        when(persistence.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.revoke(owner.getId(), foreign.getId(), ownerCaller))
                .isInstanceOf(ApiKeyNotFoundException.class).hasMessageContaining(foreign.getId().toString());
        assertThatThrownBy(() -> service.revoke(owner.getId(), unknown, ownerCaller))
                .isInstanceOf(ApiKeyNotFoundException.class);
        assertThatThrownBy(() -> service.revoke(owner.getId(), foreign.getId(),
                new OperativeCaller("syn-orga", Set.of("ORGA"), UUID.randomUUID())))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).delete(any(), any());
    }

    @Test
    void aValidKeySignsInWithTheRolesOfTheProfileAndRecordsTheUse() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKey key = issue(owner.getId(), secret, NOW_UTC.plusDays(1));
        when(persistence.findByPrefix(secret.prefix())).thenReturn(List.of(key));
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));

        Optional<ApiKeySignIn> signIn = service.authenticate(secret.value());

        assertThat(signIn).hasValueSatisfying(result -> {
            assertThat(result.keyId()).isEqualTo(key.getId());
            assertThat(result.prefix()).isEqualTo(key.getPrefix());
            assertThat(result.profileId()).isEqualTo(owner.getId());
            assertThat(result.userName()).isEqualTo("syn-owner");
            assertThat(result.issuer()).isEqualTo(ISSUER);
            assertThat(result.subject()).isEqualTo("sub-syn-owner");
            assertThat(result.roles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER);
        });
        verify(persistence).recordUse(key.getId(), NOW_UTC);
    }

    @Test
    void aRecentUseIsNotWrittenAgain() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKey key = issue(owner.getId(), secret, null).usedAt(NOW_UTC.minusSeconds(30));
        when(persistence.findByPrefix(secret.prefix())).thenReturn(List.of(key));
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));

        assertThat(service.authenticate(secret.value())).isPresent();
        verify(persistence, never()).recordUse(any(), any());
    }

    @Test
    void malformedUnknownAndWrongKeysAreRefused() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKey key = issue(owner.getId(), secret, null);
        ApiKeySecret wrong = new ApiKeySecret(secret.prefix()
                + ApiKeySecret.generate(new SecureRandom()).value().substring(13));
        when(persistence.findByPrefix(secret.prefix())).thenReturn(List.of(key));

        assertThat(service.authenticate(null)).isEmpty();
        assertThat(service.authenticate("Bearer something")).isEmpty();
        assertThat(service.authenticate(wrong.value())).isEmpty();
        ApiKeySecret unknown = ApiKeySecret.generate(new SecureRandom());
        when(persistence.findByPrefix(unknown.prefix())).thenReturn(List.of());
        assertThat(service.authenticate(unknown.value())).isEmpty();
        verify(persistence, never()).recordUse(any(), any());
    }

    @Test
    void anExpiredKeyAndTheKeyOfADeactivatedOrMissingProfileAreRefused() {
        ApiKeySecret expiredSecret = ApiKeySecret.generate(new SecureRandom());
        ApiKey expired = issue(owner.getId(), expiredSecret, NOW_UTC);
        when(persistence.findByPrefix(expiredSecret.prefix())).thenReturn(List.of(expired));
        assertThat(service.authenticate(expiredSecret.value())).isEmpty();

        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKey key = issue(owner.getId(), secret, null);
        when(persistence.findByPrefix(secret.prefix())).thenReturn(List.of(key));
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner.delete(CLOCK)));
        assertThat(service.authenticate(secret.value())).isEmpty();

        when(profiles.findById(owner.getId())).thenReturn(Optional.empty());
        assertThat(service.authenticate(secret.value())).isEmpty();
        verify(persistence, never()).recordUse(any(), any());
    }

    @Test
    void theSignInNeedsKeyProfileAndUserName() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> new ApiKeySignIn(null, "p", id, "u", null, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ApiKeySignIn(id, "p", null, "u", null, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ApiKeySignIn(id, "p", id, null, null, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThat(new ApiKeySignIn(id, "p", id, "u", null, null, null).roles()).isEmpty();
        assertThatThrownBy(() -> new IssuedApiKey(null, "s")).isInstanceOf(NullPointerException.class);
        ApiKey key = issue(id, ApiKeySecret.generate(new SecureRandom()), null);
        assertThatThrownBy(() -> new IssuedApiKey(key, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void aRequestGetsOnlyTheRolesOfTheKeyThatTheOwnerStillHoldsAndTheRateLimit() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKey key = ApiKey.issue(owner.getId(), secret, SHA, "SYN", Set.of(UserRole.HANDLER, UserRole.JUDGE),
                NOW_UTC.plusDays(1), CLOCK).withRateLimit(30, CLOCK);
        when(persistence.findByPrefix(secret.prefix())).thenReturn(List.of(key));
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));

        // The owner holds HANDLER and COMMANDER: JUDGE, which the owner lost, and COMMANDER, which the key lacks,
        // are not used.
        assertThat(service.authenticate(secret.value())).hasValueSatisfying(result -> {
            assertThat(result.roles()).containsExactly(UserRole.HANDLER);
            assertThat(result.rateLimit()).isEqualTo(30);
            assertThat(result.isRateLimited()).isTrue();
        });
    }

    @Test
    void aKeyWithoutExpiryExpiresAtItsCreationPlusTheMaximumOfItsRoles() {
        ApiKeySecret standard = ApiKeySecret.generate(new SecureRandom());
        Clock created = Clock.offset(CLOCK, java.time.Duration.ofDays(-800));
        when(persistence.findByPrefix(standard.prefix())).thenReturn(List.of(ApiKey.issue(owner.getId(), standard,
                SHA, "SYN", OWNER_ROLES, null, created)));
        ApiKeySecret privileged = ApiKeySecret.generate(new SecureRandom());
        Clock recent = Clock.offset(CLOCK, java.time.Duration.ofDays(-100));
        when(persistence.findByPrefix(privileged.prefix())).thenReturn(List.of(ApiKey.issue(owner.getId(),
                privileged, SHA, "SYN", Set.of(UserRole.ORGA), null, recent)));
        ApiKeySecret young = ApiKeySecret.generate(new SecureRandom());
        when(persistence.findByPrefix(young.prefix())).thenReturn(List.of(ApiKey.issue(owner.getId(), young, SHA,
                "SYN", OWNER_ROLES, null, recent)));
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));

        assertThat(service.authenticate(standard.value())).as("older than two years").isEmpty();
        assertThat(service.authenticate(privileged.value())).as("privileged and older than three months").isEmpty();
        assertThat(service.authenticate(young.value())).as("younger than two years").isPresent();
    }

    @Test
    void theOwnerReadsAKeyOthersDoNot() {
        ApiKey key = issue(owner.getId(), ApiKeySecret.generate(new SecureRandom()), NOW_UTC.plusDays(1));
        when(persistence.findById(key.getId())).thenReturn(Optional.of(key));

        assertThat(service.get(owner.getId(), key.getId(), ownerCaller)).isEqualTo(key);
        assertThat(service.get(owner.getId(), key.getId(), admin())).isEqualTo(key);
        assertThatThrownBy(() -> service.get(UUID.randomUUID(), key.getId(), admin()))
                .isInstanceOf(ApiKeyNotFoundException.class);
        assertThatThrownBy(() -> service.get(owner.getId(), key.getId(),
                new OperativeCaller("syn-orga", Set.of("ORGA"), UUID.randomUUID())))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void theOwnerChangesRolesAndExtendsTheExpiry() {
        ApiKey key = issue(owner.getId(), ApiKeySecret.generate(new SecureRandom()), NOW_UTC.plusDays(1));
        when(persistence.findById(key.getId())).thenReturn(Optional.of(key));
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(persistence.update(any(), any())).thenAnswer(call -> Optional.of(call.getArgument(0)));

        ApiKey changed = service.update(owner.getId(), key.getId(), ApiKeyChange.ofDetails(
                new ApiKeyDetails(" SYN renamed ", Set.of(UserRole.COMMANDER), NOW_UTC.plusYears(2))), ownerCaller);

        assertThat(changed.getDescription()).isEqualTo("SYN renamed");
        assertThat(changed.getRoles()).containsExactly(UserRole.COMMANDER);
        assertThat(changed.getExpires()).isEqualTo(NOW_UTC.plusYears(2));
        assertThat(changed.getRateLimit()).isEqualTo(ApiKey.UNLIMITED);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).update(any(), entry.capture());
        assertThat(entry.getValue().getType()).isEqualTo(HistoryType.PRIVATE);
        assertThat(entry.getValue().getCreator()).isEqualTo(owner.getId());
        assertThat(entry.getValue().getData()).isEqualTo("Changed API key " + key.getPrefix()
                + ": roles COMMANDER; expires " + NOW_UTC.plusYears(2) + "; rate limit unlimited");
    }

    @Test
    void aChangeThatMakesAKeyPrivilegedRejectsAnExpiryBeyondThePrivilegedMaximum() {
        UserProfile judge = owner.withRoles(Set.of(UserRole.HANDLER, UserRole.JUDGE), CLOCK);
        ApiKey key = issue(owner.getId(), ApiKeySecret.generate(new SecureRandom()), NOW_UTC.plusYears(1));
        when(persistence.findById(key.getId())).thenReturn(Optional.of(key));
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(judge));

        assertThatThrownBy(() -> service.update(owner.getId(), key.getId(), ApiKeyChange.ofDetails(
                new ApiKeyDetails("SYN", Set.of(UserRole.JUDGE), key.getExpires())), ownerCaller))
                .isInstanceOfSatisfying(InvalidApiKeyException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(Violation.of("expires",
                                ApiKeyService.EXPIRY_TOO_LATE, ApiKeyLifetime.DEFAULT_PRIVILEGED)));
        verify(persistence, never()).update(any(), any());
    }

    @Test
    void onlyAnAdminChangesTheRateLimitAndOnlyTheOwnerTheDetails() {
        ApiKey key = issue(owner.getId(), ApiKeySecret.generate(new SecureRandom()), NOW_UTC.plusDays(1));
        when(persistence.findById(key.getId())).thenReturn(Optional.of(key));
        when(persistence.update(any(), any())).thenAnswer(call -> Optional.of(call.getArgument(0)));
        OperativeCaller admin = admin();

        ApiKey limited = service.update(owner.getId(), key.getId(), ApiKeyChange.ofRateLimit(120), admin);
        assertThat(limited.getRateLimit()).isEqualTo(120);
        assertThat(limited.getRoles()).isEqualTo(key.getRoles());
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).update(any(), entry.capture());
        assertThat(entry.getValue().getData()).endsWith("; rate limit 120/min");
        assertThat(entry.getValue().getCreator()).isEqualTo(admin.profileId());
        assertThat(service.update(owner.getId(), key.getId(), ApiKeyChange.ofRateLimit(ApiKey.UNLIMITED), admin)
                .getRateLimit()).isEqualTo(ApiKey.UNLIMITED);

        assertThatThrownBy(() -> service.update(owner.getId(), key.getId(), ApiKeyChange.ofRateLimit(10),
                ownerCaller)).as("the owner is no admin").isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(owner.getId(), key.getId(), ApiKeyChange.ofRateLimit(10),
                new OperativeCaller("syn-judge", Set.of("JUDGE"), UUID.randomUUID())))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(owner.getId(), key.getId(), ApiKeyChange.ofRateLimit(10),
                new OperativeCaller("", Set.of("ADMIN")))).isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(owner.getId(), key.getId(),
                ApiKeyChange.ofDetails(details("SYN", NOW_UTC.plusDays(2))), admin))
                .as("an admin changes no details of another user").isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void anAdminWhoOwnsTheKeyChangesBothAndTheRateLimitStaysInRange() {
        UserProfile adminProfile = owner.withRoles(Set.of(UserRole.HANDLER, UserRole.ADMIN), CLOCK);
        OperativeCaller ownAdmin = new OperativeCaller("syn-owner", Set.of("HANDLER", "ADMIN"), owner.getId());
        ApiKey key = issue(owner.getId(), ApiKeySecret.generate(new SecureRandom()), NOW_UTC.plusDays(1));
        when(persistence.findById(key.getId())).thenReturn(Optional.of(key));
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(adminProfile));
        when(persistence.update(any(), any())).thenAnswer(call -> Optional.of(call.getArgument(0)));

        ApiKey changed = service.update(owner.getId(), key.getId(), new ApiKeyChange(
                new ApiKeyDetails("SYN", Set.of(UserRole.ADMIN), NOW_UTC.plusMonths(3)), 5), ownAdmin);
        assertThat(changed.getRoles()).containsExactly(UserRole.ADMIN);
        assertThat(changed.getRateLimit()).isEqualTo(5);

        for (int invalid : new int[]{0, -2, ApiKey.MAX_RATE_LIMIT + 1}) {
            assertThatThrownBy(() -> service.update(owner.getId(), key.getId(), ApiKeyChange.ofRateLimit(invalid),
                    ownAdmin))
                    .isInstanceOfSatisfying(InvalidApiKeyException.class, error ->
                            assertThat(error.violationCodes()).containsExactly(Violation.of("rateLimit",
                                    ApiKeyService.RATE_LIMIT_RANGE, ApiKey.MAX_RATE_LIMIT)));
        }
        assertThat(service.update(owner.getId(), key.getId(), ApiKeyChange.ofRateLimit(ApiKey.MAX_RATE_LIMIT),
                ownAdmin).getRateLimit()).isEqualTo(ApiKey.MAX_RATE_LIMIT);
    }

    @Test
    void aChangeOfAMissingKeyOrProfileOrOfADeactivatedProfileFails() {
        ApiKey key = issue(owner.getId(), ApiKeySecret.generate(new SecureRandom()), NOW_UTC.plusDays(1));
        ApiKeyChange change = ApiKeyChange.ofDetails(details("SYN", NOW_UTC.plusDays(2)));

        assertThatThrownBy(() -> service.update(owner.getId(), key.getId(), null, ownerCaller))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(owner.getId(), key.getId(), new ApiKeyChange(null, null),
                ownerCaller)).isInstanceOf(IllegalArgumentException.class);
        when(persistence.findById(any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(owner.getId(), UUID.randomUUID(), change, ownerCaller))
                .isInstanceOf(ApiKeyNotFoundException.class);
        when(persistence.findById(key.getId())).thenReturn(Optional.of(key));
        when(profiles.findById(owner.getId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(owner.getId(), key.getId(), change, ownerCaller))
                .isInstanceOf(UserProfileNotFoundException.class);
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner.delete(CLOCK)));
        assertThatThrownBy(() -> service.update(owner.getId(), key.getId(), change, ownerCaller))
                .isInstanceOf(OperativeAccessDeniedException.class);
        // A key revoked between the read and the write is not found.
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(persistence.update(any(), any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(owner.getId(), key.getId(), change, ownerCaller))
                .isInstanceOf(ApiKeyNotFoundException.class);
    }

    /** A key of the owner whose profile has the given time of the last role check. */
    private ApiKeySecret keyOfOwnerCheckedAt(final OffsetDateTime verified) {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        owner = owner.toBuilder().rolesVerified(verified).build();
        // The key carries every role, so the roles of the request are exactly the checked roles of the owner.
        when(persistence.findByPrefix(secret.prefix())).thenReturn(List.of(ApiKey.issue(owner.getId(), secret, SHA,
                "SYN", EnumSet.allOf(UserRole.class), null, CLOCK)));
        when(profiles.findById(owner.getId())).thenReturn(Optional.of(owner));
        return secret;
    }

    @Test
    void recentRolesAreUsedWithoutAskingTheIdentityProvider() {
        ApiKeySecret secret = keyOfOwnerCheckedAt(NOW_UTC.minus(ApiKeyService.DEFAULT_ROLE_CHECK_INTERVAL)
                .plusSeconds(1));

        assertThat(service.authenticate(secret.value())).isPresent();
        verify(identityProvider, never()).activeRoles(any());
        verify(profiles, never()).recordRolesVerified(any(), any());
    }

    @Test
    void staleUnchangedRolesAreCheckedAndTheCheckIsRecorded() {
        ApiKeySecret secret = keyOfOwnerCheckedAt(NOW_UTC.minus(ApiKeyService.DEFAULT_ROLE_CHECK_INTERVAL));
        when(identityProvider.activeRoles("sub-syn-owner"))
                .thenReturn(Optional.of(Set.of(UserRole.HANDLER, UserRole.COMMANDER)));

        assertThat(service.authenticate(secret.value())).hasValueSatisfying(result ->
                assertThat(result.roles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER));
        verify(profiles).recordRolesVerified(owner.getId(), NOW_UTC);
        verify(profiles, never()).save(any(), any());
    }

    @Test
    void neverCheckedRolesAreChecked() {
        ApiKeySecret secret = keyOfOwnerCheckedAt(null);
        when(identityProvider.activeRoles("sub-syn-owner"))
                .thenReturn(Optional.of(Set.of(UserRole.HANDLER, UserRole.COMMANDER)));

        assertThat(service.authenticate(secret.value())).isPresent();
        verify(identityProvider).activeRoles("sub-syn-owner");
    }

    @Test
    void aRevokedRoleTakesEffectAndIsStoredWithAHistoryEntry() {
        ApiKeySecret secret = keyOfOwnerCheckedAt(NOW_UTC.minusHours(1));
        when(identityProvider.activeRoles("sub-syn-owner")).thenReturn(Optional.of(Set.of(UserRole.HANDLER,
                UserRole.JUDGE)));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));

        assertThat(service.authenticate(secret.value())).hasValueSatisfying(result ->
                assertThat(result.roles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.JUDGE));

        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(profiles).save(saved.capture(), entry.capture());
        assertThat(saved.getValue().getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.JUDGE);
        assertThat(saved.getValue().getRolesVerified()).isEqualTo(NOW_UTC);
        assertThat(entry.getValue().getData()).isEqualTo(
                "Synchronised roles with the identity provider for an API key: granted JUDGE; revoked COMMANDER");
        assertThat(entry.getValue().getOwnerId()).isEqualTo(owner.getId());
        verify(profiles, never()).recordRolesVerified(any(), any());
    }

    @Test
    void allRolesRevokedLeavesARequestWithoutRoles() {
        ApiKeySecret secret = keyOfOwnerCheckedAt(NOW_UTC.minusHours(1));
        when(identityProvider.activeRoles("sub-syn-owner")).thenReturn(Optional.of(Set.of()));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));

        assertThat(service.authenticate(secret.value())).hasValueSatisfying(result ->
                assertThat(result.roles()).isEmpty());
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(profiles).save(any(), entry.capture());
        assertThat(entry.getValue().getData()).endsWith("granted none; revoked HANDLER, COMMANDER");
    }

    @Test
    void aDisabledOrMissingAccountIsRefused() {
        ApiKeySecret secret = keyOfOwnerCheckedAt(NOW_UTC.minusHours(1));
        when(identityProvider.activeRoles("sub-syn-owner")).thenReturn(Optional.empty());

        assertThat(service.authenticate(secret.value())).isEmpty();
        verify(persistence, never()).recordUse(any(), any());
        verify(profiles, never()).recordRolesVerified(any(), any());
    }

    @Test
    void aFailureOfTheIdentityProviderIsRefused() {
        ApiKeySecret secret = keyOfOwnerCheckedAt(NOW_UTC.minusHours(1));
        when(identityProvider.activeRoles("sub-syn-owner"))
                .thenThrow(new IdentityProviderUnavailableException("SYN unavailable"));

        assertThat(service.authenticate(secret.value())).isEmpty();
        verify(persistence, never()).recordUse(any(), any());
    }
}
