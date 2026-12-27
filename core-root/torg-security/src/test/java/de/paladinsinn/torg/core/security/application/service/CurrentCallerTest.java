/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyChange;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ApiKeyFormat;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The roles of the caller of a privileged change of a profile (ADR-064): only the roles of the request that the stored
 * profile of the caller still holds count, and every use case that a role authorizes follows this rule. All data is
 * synthetic.
 */
class CurrentCallerTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final UUID CALLER = UUID.fromString("0c000000-0000-4000-8000-000000000001");
    private static final UUID TARGET = UUID.fromString("0c000000-0000-4000-8000-000000000002");

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final ProfileHistoryPersistencePort history = mock(ProfileHistoryPersistencePort.class);
    private final IdentityProviderRolePort idp = mock(IdentityProviderRolePort.class);
    private final LinkCodePersistencePort codes = mock(LinkCodePersistencePort.class);
    private final ApiKeyPersistencePort keys = mock(ApiKeyPersistencePort.class);
    private final ProfileAccess access = new ProfileAccess(Fixtures.dcisPolicy(false));
    private UserProfile target;

    @BeforeEach
    void setUp() {
        target = UserProfile.newFor(TARGET, new UserProfile.Identity(ISSUER, "sub-target"), "syn-target", "Syn", null,
                Set.of(Fixtures.HANDLER), null, clock).toBuilder().version(1L).build();
        when(profiles.findById(TARGET)).thenReturn(Optional.of(target));
        when(profiles.save(any(), any())).thenAnswer(call -> call.getArgument(0));
    }

    private static SecurityCaller caller(final UUID profileId, final String... roles) {
        return new SecurityCaller(profileId, ISSUER, "sub-caller", Set.of(roles));
    }

    private UserProfileService service() {
        return new UserProfileService(profiles, history, idp, new UserProfilePolicy(new ProfileExtensions(List.of())),
                access, List.of(), clock, UUID::randomUUID);
    }

    private AccountLifecycleService lifecycle() {
        return new AccountLifecycleService(profiles, codes, access, Period.ofYears(3), clock, UUID::randomUUID);
    }

    private ApiKeyService apiKeys() {
        return ApiKeyService.builder().persistence(keys).profiles(profiles).identityProvider(idp).access(access)
                .format(new ApiKeyFormat("syn_"))
                .digest(new HmacSecretDigest(Map.of("k1", Fixtures.KEY), "k1", HmacSecretDigest.API_KEY_CONTEXT))
                .lifetime(new ApiKeyLifetime(Period.ofYears(2), Period.ofMonths(3), Set.of(Fixtures.ADMIN)))
                .roleCheckInterval(Duration.ofMinutes(15)).random(new SecureRandom()).clock(clock)
                .ids(UUID::randomUUID).build();
    }

    // ---- the roles that count ----

    @Test
    void aCallerWithoutIdentityOrRolesIsNotRead() {
        SecurityCaller noRoles = caller(CALLER);

        assertThat(CurrentCaller.of(SecurityCaller.anonymous(), TARGET, profiles)).isEqualTo(SecurityCaller.anonymous());
        assertThat(CurrentCaller.of(noRoles, TARGET, profiles)).isSameAs(noRoles);
        verifyNoInteractions(history, idp);
        verify(profiles, never()).lockAndReadRoles(any(), any());
    }

    @Test
    void onlyTheRolesOfTheRequestThatTheProfileStillHoldsCount() {
        when(profiles.lockAndReadRoles(CALLER, TARGET)).thenReturn(Set.of(Fixtures.JUDGE, Fixtures.ORGA));

        assertThat(CurrentCaller.of(caller(CALLER, Fixtures.ADMIN, Fixtures.JUDGE), TARGET, profiles))
                .as("admin was revoked, orga was granted after the sign-in")
                .isEqualTo(caller(CALLER, Fixtures.JUDGE));
        assertThat(CurrentCaller.of(caller(CALLER, Fixtures.JUDGE, Fixtures.ORGA), TARGET, profiles))
                .isEqualTo(caller(CALLER, Fixtures.JUDGE, Fixtures.ORGA));
    }

    @Test
    void aScopedRoleCountsExactly() {
        when(profiles.lockAndReadRoles(CALLER, TARGET)).thenReturn(Set.of(Fixtures.EDITOR_A));

        assertThat(CurrentCaller.of(caller(CALLER, Fixtures.EDITOR_A, Fixtures.EDITOR_B, Fixtures.CHIEF), TARGET,
                profiles).roles()).containsExactly(Fixtures.EDITOR_A);
    }

    @Test
    void aCallerWhoseSignInStoredNoProfileIsFoundByTheIdentity() {
        when(profiles.findByIdentity(ISSUER, "sub-caller")).thenReturn(Optional.of(
                target.toBuilder().id(CALLER).build()));
        when(profiles.lockAndReadRoles(CALLER, TARGET)).thenReturn(Set.of());

        assertThat(CurrentCaller.of(caller(null, Fixtures.ADMIN), TARGET, profiles)).isEqualTo(caller(null));
    }

    @Test
    void aCallerWithoutAnyStoredProfileKeepsTheRolesOfTheToken() {
        SecurityCaller technical = caller(null, Fixtures.ADMIN);
        when(profiles.findByIdentity(ISSUER, "sub-caller")).thenReturn(Optional.empty());

        assertThat(CurrentCaller.of(technical, TARGET, profiles)).isSameAs(technical);
        verify(profiles, never()).lockAndReadRoles(any(), any());
        assertThat(service().lock(TARGET, technical).isLocked()).isTrue();
    }

    // ---- every use case that a role authorizes ----

    private ThrowingCallable change(final String name, final SecurityCaller caller) {
        UUID key = UUID.randomUUID();
        return switch (name) {
            case "update" -> () -> service().update(TARGET,
                    new UserProfileChanges(1L, "Syn New", false, "UTC", null), caller);
            case "lock" -> () -> service().lock(TARGET, caller);
            case "unlock" -> () -> service().unlock(TARGET, caller);
            case "restore" -> () -> service().restore(TARGET, caller);
            case "changeRoles" -> () -> service().changeRoles(TARGET, Set.of(Fixtures.ADMIN), null, caller);
            case "grantRole" -> () -> service().grantRole(TARGET, Fixtures.ADMIN, caller);
            case "revokeRole" -> () -> service().revokeRole(TARGET, Fixtures.HANDLER, caller);
            case "reloadRoles" -> () -> service().reloadRoles(TARGET, caller);
            case "addHistoryEntry" -> () -> service().addHistoryEntry(TARGET, HistoryVisibility.SECRET, "syn", caller);
            case "close" -> () -> lifecycle().close(TARGET, caller);
            case "retentionHold" -> () -> lifecycle().setRetentionHold(TARGET, true, caller);
            case "unlink" -> () -> new DiscordLinkServiceFixture().unlink(caller);
            case "rateLimit" -> () -> apiKeys().update(TARGET, key, new ApiKeyChange(null, 5), caller);
            case "revokeKey" -> () -> apiKeys().revoke(TARGET, key, caller);
            default -> throw new IllegalArgumentException(name);
        };
    }

    @ParameterizedTest
    @ValueSource(strings = {"update", "lock", "unlock", "restore", "changeRoles", "grantRole", "revokeRole",
        "reloadRoles", "addHistoryEntry", "close", "retentionHold", "unlink", "rateLimit", "revokeKey"})
    void anAdministratorWhoLostTheRoleChangesNothing(final String name) {
        when(profiles.lockAndReadRoles(CALLER, TARGET)).thenReturn(Set.of(Fixtures.HANDLER));

        assertThatThrownBy(change(name, caller(CALLER, Fixtures.ADMIN, Fixtures.HANDLER))).as(name)
                .isInstanceOfAny(ProfileAccessDeniedException.class, ProfileNotFoundException.class);

        verify(profiles).lockAndReadRoles(CALLER, TARGET);
        verify(profiles, never()).save(any(), any());
        verifyNoInteractions(idp, history, keys);
    }

    /** The Discord link with the ports of this test. */
    private final class DiscordLinkServiceFixture {
        private void unlink(final SecurityCaller caller) {
            HmacSecretDigest digest = new HmacSecretDigest(Map.of("k1", Fixtures.KEY), "k1",
                    HmacSecretDigest.LINK_CODE_CONTEXT);
            DiscordLinkService.builder().profiles(profiles).codes(codes).access(access).codeDigest(digest)
                    .discordIdDigest(digest).linkCodeLifetime(Duration.ofMinutes(10)).random(new SecureRandom())
                    .clock(clock).ids(UUID::randomUUID).build().unlink(TARGET, caller);
        }
    }
}
