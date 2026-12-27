/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.AttributeAccess;
import de.paladinsinn.torg.core.security.domain.AttributeType;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.domain.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The use cases of the user profiles (ADR-056, ADR-064): visibility, edits, lock, restore, the role change with
 * Keycloak first and compensation, the DriveThruRPG API key, and the login sync. Adapted from the DCIS tests
 * {@code UserProfileServiceTest}, {@code UserProfileServiceLoginRoleCheckTest}, and {@code UserProfileTimeZoneServiceTest};
 * the DCIS-specific parts (base role, blacklist, commander factions, judge events, resignation) are not part of the
 * shared function. All data is synthetic.
 */
class UserProfileServiceTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final UUID OWN_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final SecurityCaller OWNER = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of());
    private static final SecurityCaller ADMIN = new SecurityCaller(ADMIN_ID, ISSUER, "sub-admin",
            Set.of(Fixtures.ADMIN));
    private static final SecurityCaller CHIEF = new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-chief",
            Set.of(Fixtures.CHIEF));
    private static final ProfileAttributeDefinition LEVEL = new ProfileAttributeDefinition("level",
            AttributeType.STRING, null, null, false, false, 10, AttributeAccess.OWNER, AttributeAccess.OWNER);

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort persistence = mock(UserProfilePersistencePort.class);
    private final ProfileHistoryPersistencePort history = mock(ProfileHistoryPersistencePort.class);
    private final IdentityProviderRolePort idp = mock(IdentityProviderRolePort.class);
    private final ProfileExtension extension = mock(ProfileExtension.class);
    private UserProfileService service;
    private UserProfileService leanService;

    @BeforeEach
    void setUp() {
        UserProfilePolicy policy = new UserProfilePolicy(new ProfileExtensions(List.of(LEVEL)));
        service = new UserProfileService(persistence, history, idp, policy, new ProfileAccess(Fixtures.policy()),
                List.of(extension), clock, UUID::randomUUID);
        leanService = new UserProfileService(persistence, history, idp, policy,
                new ProfileAccess(Fixtures.policy(Fixtures.CHIEF)), List.of(extension), clock, UUID::randomUUID);
        when(persistence.save(any(), any())).thenAnswer(call -> call.getArgument(0));
        when(extension.violationsOf(any(), any(), anyString())).thenReturn(List.of());
        when(persistence.lockAndReadRoles(any(), any())).thenReturn(Fixtures.EVERY_ROLE);
    }

    private UserProfile own(final String... roles) {
        UserProfile profile = UserProfile.newFor(OWN_ID, new UserProfile.Identity(ISSUER, "sub-own"), "syn-own",
                "Syn Own", null, Set.of(roles), null, clock).toBuilder().version(3L).build();
        when(persistence.findById(OWN_ID)).thenReturn(Optional.of(profile));
        return profile;
    }

    private ProfileHistoryEvent savedEvent() {
        ArgumentCaptor<ProfileHistoryEvent> event = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(persistence).save(any(), event.capture());
        return event.getValue();
    }

    // ---- queries ----

    @Test
    void meIsTheProfileOfTheIdentity() {
        UserProfile profile = own();
        when(persistence.findByIdentity(ISSUER, "sub-own")).thenReturn(Optional.of(profile));
        assertThat(service.findOwn(OWNER)).contains(profile);
        assertThat(service.findOwn(SecurityCaller.anonymous())).isEmpty();
    }

    @Test
    void onlyTheOwnerAndTheAdminSeeAProfile() {
        UserProfile profile = own();
        assertThat(service.get(OWN_ID, OWNER)).isEqualTo(profile);
        assertThat(service.get(OWN_ID, ADMIN)).isEqualTo(profile);
        assertThatThrownBy(() -> service.get(OWN_ID, CHIEF)).isInstanceOf(ProfileNotFoundException.class);
        assertThat(leanService.get(OWN_ID, CHIEF)).as("lean list switch on").isEqualTo(profile);
        assertThatThrownBy(() -> service.get(UUID.randomUUID(), ADMIN)).isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void theAdminListsAllAndListersOnlyActiveProfiles() {
        UserProfileFilter all = new UserProfileFilter(null, null, true, true);
        Page<UserProfile> page = new Page<>(List.of(), 0, 10, 0);
        when(persistence.find(any(), any())).thenReturn(page);

        assertThat(service.list(all, new PageRequest(0, 10), ADMIN)).isSameAs(page);
        verify(persistence).find(eq(all), any());
        leanService.list(all, new PageRequest(0, 10), CHIEF);
        verify(persistence).find(eq(UserProfileFilter.ACTIVE), any());
        assertThatThrownBy(() -> service.list(all, new PageRequest(0, 10), CHIEF))
                .isInstanceOf(ProfileAccessDeniedException.class);
    }

    @Test
    void theHistoryIsForTheOwnerAndTheAdmin() {
        own();
        Page<ProfileHistoryEvent> page = new Page<>(List.of(), 0, 10, 0);
        when(history.findByProfile(eq(OWN_ID), any(), any(), any())).thenReturn(page);
        assertThat(service.history(OWN_ID, new PageRequest(0, 10), OWNER)).isSameAs(page);
        assertThatThrownBy(() -> leanService.history(OWN_ID, new PageRequest(0, 10), CHIEF))
                .isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void theCallerGetsTheAttributesItEditsAndSees() {
        UserProfile profile = own().toBuilder().attributes(Map.of("level", "x", "unconfigured", "y")).build();
        when(persistence.findById(OWN_ID)).thenReturn(Optional.of(profile));
        assertThat(service.editableAttributes(OWN_ID, OWNER)).containsExactly(LEVEL);
        assertThat(service.editableAttributes(OWN_ID, ADMIN)).containsExactly(LEVEL);
        assertThatThrownBy(() -> service.editableAttributes(OWN_ID, CHIEF))
                .isInstanceOf(ProfileNotFoundException.class);
        assertThat(service.visibleAttributes(profile, OWNER)).containsOnlyKeys("level");
        assertThat(leanService.visibleAttributes(profile, CHIEF)).isEmpty();
    }

    // ---- update ----

    @Test
    void theOwnerChangesTheDetailsAndTheHistoryNamesTheFieldsOnly() {
        own();
        UserProfile changed = service.update(OWN_ID, new UserProfileChanges(3L, "New Name", true, "Europe/Berlin",
                Map.of("level", "high")), OWNER);

        assertThat(changed.getName()).isEqualTo("New Name");
        assertThat(changed.getAttributes()).containsEntry("level", "high");
        ProfileHistoryEvent event = savedEvent();
        assertThat(event.type()).isEqualTo(ProfileHistoryType.MODIFIED);
        assertThat(event.creatorProfileId()).isEqualTo(OWN_ID);
        assertThat(event.data()).isEqualTo("changed: name, publiclyVisible, timeZone, attribute level")
                .doesNotContain("New Name");
        verify(extension).violationsOf(any(), eq(LEVEL), eq("high"));
    }

    @Test
    void anUnchangedProfileIsNotStored() {
        UserProfile profile = own();
        assertThat(service.update(OWN_ID, new UserProfileChanges(null, "Syn Own", false, null, null), ADMIN))
                .isSameAs(profile);
        UserProfile withLevel = profile.toBuilder().attributes(Map.of("level", "x")).build();
        when(persistence.findById(OWN_ID)).thenReturn(Optional.of(withLevel));
        assertThat(service.update(OWN_ID, new UserProfileChanges(null, "Syn Own", false, "UTC",
                Map.of("level", " x ")), OWNER)).isSameAs(withLevel);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void invalidDataStaleVersionsAndStrangersAreRefused() {
        own();
        when(extension.violationsOf(any(), any(), eq("bad"))).thenReturn(List.of(Violation.of("level", "x")));
        assertThatThrownBy(() -> service.update(OWN_ID, new UserProfileChanges(2L, "n", false, null, null), OWNER))
                .isInstanceOf(ConcurrentChangeException.class);
        assertThatThrownBy(() -> service.update(OWN_ID, new UserProfileChanges(null, " ", false, null,
                Map.of("unknown", "x")), OWNER))
                .isInstanceOfSatisfying(InvalidProfileException.class,
                        e -> assertThat(e.getViolations()).hasSize(2));
        assertThatThrownBy(() -> service.update(OWN_ID, new UserProfileChanges(null, "n", false, null,
                Map.of("level", "bad")), OWNER)).isInstanceOf(InvalidProfileException.class);
        assertThatThrownBy(() -> service.update(OWN_ID, new UserProfileChanges(null, "n", false, null, null), CHIEF))
                .isInstanceOf(ProfileNotFoundException.class);
    }

    // ---- lock, unlock, restore ----

    @Test
    void theAdminLocksAndUnlocksOthersButNeverTheOwnProfile() {
        UserProfile profile = own();
        UserProfile locked = service.lock(OWN_ID, ADMIN);
        assertThat(locked.isLocked()).isTrue();
        assertThat(savedEvent().type()).isEqualTo(ProfileHistoryType.LOCKED);

        when(persistence.findById(OWN_ID)).thenReturn(Optional.of(locked));
        assertThat(service.lock(OWN_ID, ADMIN)).isSameAs(locked);
        assertThat(service.unlock(OWN_ID, ADMIN).isLocked()).isFalse();
        when(persistence.findById(OWN_ID)).thenReturn(Optional.of(profile));
        assertThat(service.unlock(OWN_ID, ADMIN)).isSameAs(profile);

        SecurityCaller ownAdmin = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of(Fixtures.ADMIN));
        assertThatThrownBy(() -> service.lock(OWN_ID, ownAdmin)).isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> service.lock(OWN_ID, OWNER)).isInstanceOf(ProfileAccessDeniedException.class);
    }

    @Test
    void theAdminRestoresAClosedAccount() {
        UserProfile profile = own();
        assertThat(service.restore(OWN_ID, ADMIN)).isSameAs(profile);
        when(persistence.findById(OWN_ID)).thenReturn(Optional.of(profile.close(java.time.Period.ofYears(3), clock)));
        assertThat(service.restore(OWN_ID, ADMIN).isClosed()).isFalse();
        assertThat(savedEvent().type()).isEqualTo(ProfileHistoryType.RESTORED);
        assertThatThrownBy(() -> service.restore(OWN_ID, CHIEF)).isInstanceOf(ProfileAccessDeniedException.class);
    }

    // ---- roles ----

    @Test
    void aRoleChangeGoesToKeycloakFirstAndThenToTheProfile() {
        own(Fixtures.EDITOR_A);
        when(idp.roles("sub-own")).thenReturn(Set.of(Fixtures.EDITOR_A));
        when(idp.replaceRoles(anyString(), any())).thenReturn(Set.of(Fixtures.EDITOR_A));

        UserProfile changed = service.changeRoles(OWN_ID, Set.of(Fixtures.CHIEF, Fixtures.EDITOR_B), 3L, ADMIN);

        assertThat(changed.getRoles()).containsExactly(Fixtures.CHIEF, Fixtures.EDITOR_B);
        verify(idp).replaceRoles("sub-own", Set.of(Fixtures.CHIEF, Fixtures.EDITOR_B));
        ProfileHistoryEvent event = savedEvent();
        assertThat(event.type()).isEqualTo(ProfileHistoryType.ROLES_CHANGED);
        assertThat(event.data()).isEqualTo("granted: chief-editor, editors/SYN-B; revoked: editors/SYN-A");
    }

    @Test
    void theChiefEditorChangesOnlyEditorRoles() {
        own(Fixtures.EDITOR_A);
        when(idp.roles("sub-own")).thenReturn(Set.of(Fixtures.EDITOR_A));
        when(idp.replaceRoles(anyString(), any())).thenReturn(Set.of());
        assertThat(leanService.grantRole(OWN_ID, Fixtures.EDITOR_B, CHIEF).getRoles())
                .containsExactly(Fixtures.EDITOR_A, Fixtures.EDITOR_B);
        assertThat(leanService.revokeRole(OWN_ID, Fixtures.EDITOR_A, CHIEF).getRoles()).isEmpty();
        assertThatThrownBy(() -> leanService.grantRole(OWN_ID, Fixtures.CHIEF, CHIEF))
                .isInstanceOf(ProfileAccessDeniedException.class);
        own(Fixtures.CHIEF);
        assertThatThrownBy(() -> leanService.revokeRole(OWN_ID, Fixtures.CHIEF, CHIEF))
                .isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> service.grantRole(OWN_ID, Fixtures.EDITOR_B, CHIEF))
                .as("switch off: the chief editor sees no other profile").isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void aChiefEditorNeverSetsARoleThatKeycloakDoesNotHave() {
        own(Fixtures.ADMIN);
        when(idp.roles("sub-own")).thenReturn(Set.of(Fixtures.EDITOR_A));
        when(idp.replaceRoles(anyString(), any())).thenReturn(Set.of(Fixtures.EDITOR_A));
        String granted = "editors/core-rulebook";

        UserProfile changed = leanService.grantRole(OWN_ID, granted, CHIEF);

        verify(idp).replaceRoles("sub-own", Set.of(Fixtures.EDITOR_A, granted));
        assertThat(changed.getRoles()).containsExactlyInAnyOrder(Fixtures.EDITOR_A, granted)
                .doesNotContain(Fixtures.ADMIN);
        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        verify(persistence).save(saved.capture(), any());
        assertThat(saved.getValue().getRoles()).containsExactlyInAnyOrder(Fixtures.EDITOR_A, granted);
    }

    @Test
    void aRoleOfKeycloakThatTheProfileLacksStaysWhenAChiefEditorChangesEditorRoles() {
        own(Fixtures.EDITOR_A);
        when(idp.roles("sub-own")).thenReturn(Set.of(Fixtures.EDITOR_A, Fixtures.CHIEF, "unknown-group"));
        when(idp.replaceRoles(anyString(), any())).thenReturn(Set.of());

        UserProfile changed = leanService.revokeRole(OWN_ID, Fixtures.EDITOR_A, CHIEF);

        verify(idp).replaceRoles("sub-own", Set.of(Fixtures.CHIEF));
        assertThat(changed.getRoles()).containsExactly(Fixtures.CHIEF);
    }

    @Test
    void aChiefEditorSeesNoLockedOrClosedProfileButTheAdminDoes() {
        when(idp.roles("sub-own")).thenReturn(Set.of(Fixtures.EDITOR_A));
        when(idp.replaceRoles(anyString(), any())).thenReturn(Set.of());
        for (UserProfile inactive : List.of(own(Fixtures.EDITOR_A).lock(clock),
                own(Fixtures.EDITOR_A).close(java.time.Period.ofYears(3), clock))) {
            when(persistence.findById(OWN_ID)).thenReturn(Optional.of(inactive));

            assertThatThrownBy(() -> leanService.get(OWN_ID, CHIEF)).isInstanceOf(ProfileNotFoundException.class);
            assertThatThrownBy(() -> leanService.changeRoles(OWN_ID, Set.of(), null, CHIEF))
                    .isInstanceOf(ProfileNotFoundException.class);
            assertThatThrownBy(() -> leanService.grantRole(OWN_ID, Fixtures.EDITOR_B, CHIEF))
                    .isInstanceOf(ProfileNotFoundException.class);
            assertThatThrownBy(() -> leanService.revokeRole(OWN_ID, Fixtures.EDITOR_A, CHIEF))
                    .isInstanceOf(ProfileNotFoundException.class);
            verify(idp, never()).replaceRoles(anyString(), any());

            assertThat(leanService.get(OWN_ID, ADMIN)).isSameAs(inactive);
            assertThat(leanService.grantRole(OWN_ID, Fixtures.EDITOR_B, ADMIN).getRoles())
                    .containsExactly(Fixtures.EDITOR_A, Fixtures.EDITOR_B);
            org.mockito.Mockito.clearInvocations(idp);
        }
    }

    @Test
    void invalidRoleChangesAreRefusedBeforeKeycloak() {
        own(Fixtures.ADMIN);
        assertThatThrownBy(() -> service.changeRoles(OWN_ID, null, null, ADMIN))
                .isInstanceOf(InvalidProfileException.class);
        assertThatThrownBy(() -> service.changeRoles(OWN_ID, Set.of("nobody"), null, ADMIN))
                .isInstanceOf(InvalidProfileException.class);
        assertThatThrownBy(() -> service.changeRoles(OWN_ID, Set.of(Fixtures.ADMIN, Fixtures.CHIEF), 1L, ADMIN))
                .isInstanceOf(ConcurrentChangeException.class);
        SecurityCaller anonymousAdmin = new SecurityCaller(ADMIN_ID, null, null, Set.of(Fixtures.ADMIN));
        assertThatThrownBy(() -> service.changeRoles(OWN_ID, Set.of(), null, anonymousAdmin))
                .isInstanceOf(ProfileNotFoundException.class);
        verify(idp, never()).replaceRoles(anyString(), any());
    }

    @Test
    void nobodyRemovesTheOwnAdminRole() {
        own(Fixtures.ADMIN, Fixtures.EDITOR_A);
        SecurityCaller ownAdmin = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of(Fixtures.ADMIN));
        when(idp.roles("sub-own")).thenReturn(Set.of(Fixtures.ADMIN, Fixtures.EDITOR_A));
        when(idp.replaceRoles(anyString(), any())).thenReturn(Set.of());

        assertThatThrownBy(() -> service.changeRoles(OWN_ID, Set.of(), null, ownAdmin))
                .isInstanceOfSatisfying(InvalidProfileException.class, e -> assertThat(e.getViolations())
                        .extracting(Violation::code).containsExactly(Violation.OWN_ROLE_PROTECTED));
        assertThat(service.changeRoles(OWN_ID, Set.of(Fixtures.ADMIN), null, ownAdmin).getRoles())
                .containsExactly(Fixtures.ADMIN);
        assertThat(service.changeRoles(OWN_ID, Set.of(), null, ADMIN).getRoles()).as("another admin may").isEmpty();
    }

    @Test
    void anUnchangedRoleSetCallsNobody() {
        UserProfile profile = own(Fixtures.EDITOR_A);
        assertThat(service.changeRoles(OWN_ID, Set.of(Fixtures.EDITOR_A), 3L, ADMIN)).isSameAs(profile);
        verify(idp, never()).replaceRoles(anyString(), any());
    }

    @Test
    void aFailedSaveSetsTheRolesBackAtKeycloak() {
        own(Fixtures.EDITOR_A);
        when(idp.roles("sub-own")).thenReturn(Set.of(Fixtures.EDITOR_A));
        when(idp.replaceRoles("sub-own", Set.of(Fixtures.EDITOR_B))).thenReturn(Set.of(Fixtures.EDITOR_A));
        when(persistence.save(any(), any())).thenThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> service.changeRoles(OWN_ID, Set.of(Fixtures.EDITOR_B), null, ADMIN))
                .hasMessage("db down");
        verify(idp).replaceRoles("sub-own", Set.of(Fixtures.EDITOR_A));

        when(idp.replaceRoles("sub-own", Set.of(Fixtures.EDITOR_A)))
                .thenThrow(new IdentityProviderUnavailableException("idp down", null));
        assertThatThrownBy(() -> service.changeRoles(OWN_ID, Set.of(Fixtures.EDITOR_B), null, ADMIN))
                .as("a failed compensation keeps the original failure").hasMessage("db down");
    }

    @Test
    void theAdminReloadsTheRolesFromKeycloak() {
        UserProfile profile = own(Fixtures.EDITOR_A);
        when(idp.roles("sub-own")).thenReturn(Set.of(Fixtures.EDITOR_A, "unknown-group"));
        assertThat(service.reloadRoles(OWN_ID, ADMIN)).isSameAs(profile);

        when(idp.roles("sub-own")).thenReturn(Set.of(Fixtures.CHIEF));
        assertThat(service.reloadRoles(OWN_ID, ADMIN).getRoles()).containsExactly(Fixtures.CHIEF);
        assertThat(savedEvent().type()).isEqualTo(ProfileHistoryType.ROLES_RELOADED);
        assertThatThrownBy(() -> service.reloadRoles(OWN_ID, OWNER)).isInstanceOf(ProfileAccessDeniedException.class);
    }

    @Test
    void aReloadThatOnlyRevokesStoresTheProfile() {
        own(Fixtures.EDITOR_A);
        when(idp.roles("sub-own")).thenReturn(Set.of());
        assertThat(service.reloadRoles(OWN_ID, ADMIN).getRoles()).isEmpty();
        assertThat(savedEvent().data()).isEqualTo("granted: none; revoked: editors/SYN-A");
    }

    // ---- DriveThruRPG ----

    @Test
    void theOwnerStoresAndRemovesTheDriveThruRpgApiKey() {
        own();
        UserProfile withKey = service.setDriveThruRpgApiKey(OWN_ID, " syn-dtrpg-key ", OWNER);
        assertThat(withKey.getDriveThruRpgApiKey()).isEqualTo("syn-dtrpg-key");
        ProfileHistoryEvent event = savedEvent();
        assertThat(event.type()).isEqualTo(ProfileHistoryType.DRIVETHRU_KEY_SET);
        assertThat(event.data()).isNull();

        when(persistence.findById(OWN_ID)).thenReturn(Optional.of(withKey));
        assertThat(service.removeDriveThruRpgApiKey(OWN_ID, OWNER).hasDriveThruRpgApiKey()).isFalse();
        UserProfile without = own();
        assertThat(service.removeDriveThruRpgApiKey(OWN_ID, OWNER)).isSameAs(without);
    }

    @Test
    void onlyTheOwnerSetsAValidDriveThruRpgApiKey() {
        own();
        assertThatThrownBy(() -> service.setDriveThruRpgApiKey(OWN_ID, " ", OWNER))
                .isInstanceOf(InvalidProfileException.class);
        assertThatThrownBy(() -> service.setDriveThruRpgApiKey(OWN_ID, "k", ADMIN))
                .isInstanceOf(ProfileAccessDeniedException.class);
    }

    // ---- login ----

    private static LoginIdentity login(final String userName, final Set<String> roles) {
        return new LoginIdentity(ISSUER, "sub-own", userName, "Syn Name", "syn@example.invalid", roles,
                "Europe/Berlin");
    }

    @Test
    void theFirstWebLoginCreatesTheProfileWithTheKnownRolesAndTheBrowserZone() {
        SignedIn signedIn = service.signIn(login("syn-own", Set.of("/x", Fixtures.EDITOR_A)));

        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        ArgumentCaptor<ProfileHistoryEvent> event = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(persistence).save(saved.capture(), event.capture());
        assertThat(saved.getValue().getRoles()).containsExactly(Fixtures.EDITOR_A);
        assertThat(saved.getValue().getTimeZone()).isEqualTo("Europe/Berlin");
        assertThat(saved.getValue().getEmail()).isEqualTo("syn@example.invalid");
        assertThat(event.getValue().type()).isEqualTo(ProfileHistoryType.CREATED);
        assertThat(event.getValue().creatorProfileId()).isEqualTo(saved.getValue().getId());
        assertThat(signedIn.active()).isTrue();
        assertThat(signedIn.roles()).containsExactly(Fixtures.EDITOR_A);
        verify(persistence).recordRolesVerified(eq(saved.getValue().getId()), any(Instant.class));
    }

    @Test
    void aLoginWithoutRoleGroupsCreatesAProfileWithoutGrants() {
        SignedIn signedIn = service.signInWithBearerToken(new LoginIdentity(ISSUER, "sub-own", " ", null,
                "ä".repeat(200), null, "Europe/Berlin"));

        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        verify(persistence).save(saved.capture(), any());
        assertThat(saved.getValue().getUserName()).as("the subject stands in").isEqualTo("sub-own");
        assertThat(saved.getValue().getEmail()).as("too long, dropped").isNull();
        assertThat(saved.getValue().getTimeZone()).as("bearer tokens get UTC").isEqualTo("UTC");
        assertThat(signedIn.roles()).isEmpty();
        verify(persistence, never()).recordRolesVerified(any(), any());
    }

    @Test
    void longNamesAreCutAndAMissingUserNameUsesTheSubject() {
        service.signInWithBearerToken(new LoginIdentity(ISSUER, "sub-own", null, "n".repeat(300), null, null, null));
        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        verify(persistence).save(saved.capture(), any());
        assertThat(saved.getValue().getUserName()).isEqualTo("sub-own");
        assertThat(saved.getValue().getName()).hasSize(255);
        service.signInWithBearerToken(login("u".repeat(300), Set.of()));
    }

    @Test
    void aKnownLoginSynchronizesRolesAndUserName() {
        UserProfile profile = own(Fixtures.EDITOR_A);
        when(persistence.findByIdentity(ISSUER, "sub-own")).thenReturn(Optional.of(profile));
        when(persistence.findByUserName("syn-own")).thenReturn(Optional.of(profile));

        service.signIn(login("syn-own", Set.of(Fixtures.EDITOR_A)));
        verify(persistence, never()).save(any(), any());

        service.signIn(login("syn-renamed", Set.of(Fixtures.EDITOR_A)));
        ProfileHistoryEvent renamed = savedEvent();
        assertThat(renamed.type()).isEqualTo(ProfileHistoryType.USER_NAME_CHANGED);
        assertThat(renamed.data()).isEqualTo("user name changed");
    }

    @Test
    void aRoleChangeAtTheLoginIsOneHistoryEvent() {
        UserProfile profile = own(Fixtures.EDITOR_A);
        when(persistence.findByIdentity(ISSUER, "sub-own")).thenReturn(Optional.of(profile));
        SignedIn signedIn = service.signIn(login("syn-renamed", Set.of(Fixtures.CHIEF)));
        ProfileHistoryEvent event = savedEvent();
        assertThat(event.type()).isEqualTo(ProfileHistoryType.ROLES_SYNCHRONIZED);
        assertThat(event.data()).isEqualTo("granted: chief-editor; revoked: editors/SYN-A; user name changed");
        assertThat(signedIn.roles()).containsExactly(Fixtures.CHIEF);
    }

    @Test
    void aRoleChangeWithoutRenameAtTheLogin() {
        UserProfile profile = own(Fixtures.EDITOR_A);
        when(persistence.findByIdentity(ISSUER, "sub-own")).thenReturn(Optional.of(profile));
        service.signIn(login("syn-own", Set.of()));
        assertThat(savedEvent().data()).isEqualTo("granted: none; revoked: editors/SYN-A");
    }

    @Test
    void aLockedProfileSignsInWithoutRolesAndAClosedOneChangesNothing() {
        UserProfile locked = own(Fixtures.ADMIN).lock(clock);
        when(persistence.findByIdentity(ISSUER, "sub-own")).thenReturn(Optional.of(locked));
        SignedIn lockedIn = service.signIn(login("syn-own", Set.of(Fixtures.ADMIN)));
        assertThat(lockedIn.active()).isFalse();
        assertThat(lockedIn.roles()).isEmpty();

        UserProfile closed = own(Fixtures.ADMIN).close(java.time.Period.ofYears(3), clock);
        when(persistence.findByIdentity(ISSUER, "sub-own")).thenReturn(Optional.of(closed));
        SignedIn closedIn = service.signIn(login("other-name", Set.of()));
        assertThat(closedIn.active()).isFalse();
        assertThat(closedIn.profileId()).isEqualTo(OWN_ID);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void aUserNameOfAnotherIdentityRefusesTheLogin() {
        UserProfile other = UserProfile.newFor(UUID.randomUUID(), new UserProfile.Identity(ISSUER, "sub-other"),
                "syn-own", null, null, null, null, clock);
        when(persistence.findByUserName("syn-own")).thenReturn(Optional.of(other));
        assertThatThrownBy(() -> service.signIn(login("syn-own", Set.of())))
                .isInstanceOf(UserNameTakenException.class);
        verify(persistence, never()).save(any(), any());
    }
}
