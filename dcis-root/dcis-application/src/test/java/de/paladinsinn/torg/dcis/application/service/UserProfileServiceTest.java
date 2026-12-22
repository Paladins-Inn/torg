/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.dcis.application.port.in.SignedIn;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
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

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The use cases of the user profiles (ADR-056): visibility, editing, deactivation, the role synchronization at the
 * login, and the change of the roles at the identity provider. All names are synthetic.
 */
@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final OperativeCaller OWNER = caller("syn-owner", "HANDLER");
    private static final OperativeCaller OTHER = caller("syn-other", "HANDLER", "COMMANDER");
    private static final OperativeCaller ORGA = caller("syn-orga", "HANDLER", "ORGA");
    private static final OperativeCaller JUDGE = caller("syn-judge", "HANDLER", "JUDGE");
    private static final OperativeCaller ADMIN = caller("syn-admin", "HANDLER", "ADMIN");
    private static final PageRequest FIRST = new PageRequest(0, 10);

    /** Texts as the English bundle has them, for example "Created user-profile". */
    private static final HistoryTextPort TEXTS = (key, arguments) -> arguments.length == 0
            ? key.substring(key.lastIndexOf('.') + 1)
            : capitalized(key.substring(key.lastIndexOf('.') + 1)) + " " + arguments[0];

    @Mock
    private UserProfilePersistencePort persistence;
    @Mock
    private IdentityProviderRolePort identityProvider;
    @Mock
    private HistoryPersistencePort historyPersistence;
    @Mock
    private CatalogReferencePort catalog;

    private UserProfileService service;

    /** A signed-in caller with the OpenID Connect identity of the profiles of {@link #profile}. */
    private static OperativeCaller caller(final String userName, final String... roles) {
        return new OperativeCaller(userName, Set.of(roles), ISSUER, "sub-" + userName, profileIdOf(userName));
    }

    /** The synthetic profile id of the caller of a user name; stable, so the entries name it. */
    private static UUID profileIdOf(final String userName) {
        return UUID.nameUUIDFromBytes(userName.getBytes(StandardCharsets.UTF_8));
    }

    private static String capitalized(final String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }

    @BeforeEach
    void setUp() {
        service = new UserProfileService(persistence, identityProvider, new UserProfilePolicy(),
                new HistoryService(historyPersistence, TEXTS, CLOCK), CLOCK, catalog);
    }

    /** A handler profile with the given roles; the role HANDLER is no fixed role, so the fixture adds it. */
    private static UserProfile profile(final String userName, final boolean visible, final UserRole... roles) {
        Set<UserRole> withHandler = EnumSet.of(UserRole.HANDLER, roles);
        return UserProfile.newFor(ISSUER, "sub-" + userName, userName, "Name of " + userName, userName
                        + "@example.invalid", withHandler, CLOCK)
                .toBuilder().version(3).publiclyVisible(visible).build();
    }

    private UserProfile stored(final UserProfile profile) {
        when(persistence.findById(profile.getId())).thenReturn(Optional.of(profile));
        return profile;
    }

    private ArgumentCaptor<HistoryEntry> savedEntry() {
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(any(), entry.capture());
        return entry;
    }

    private void saveReturnsTheProfile() {
        when(persistence.save(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void theConstructorRejectsMissingCollaborators() {
        HistoryService history = new HistoryService(historyPersistence, TEXTS, CLOCK);
        UserProfilePolicy policy = new UserProfilePolicy();

        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(null, identityProvider, policy, history, CLOCK, catalog));
        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(persistence, null, policy, history, CLOCK, catalog));
        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(persistence, identityProvider, null, history, CLOCK, catalog));
        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(persistence, identityProvider, policy, null, CLOCK, catalog));
        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(persistence, identityProvider, policy, history, null, catalog));
        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(persistence, identityProvider, policy, history, CLOCK, null));
    }

    @Test
    void theHistoryOfAProfileIsControlledByItsOwner() {
        UserProfile profile = profile("syn-owner", false);

        assertThat(UserProfileQuery.historyOwner(profile).type()).isEqualTo(HistoryOwnerType.USER_PROFILE);
        assertThat(UserProfileQuery.historyOwner(profile).id()).isEqualTo(profile.getId());
        assertThat(UserProfileQuery.historyOwner(profile).controller()).as("writing needs no controller").isNull();
        assertThat(UserProfileQuery.historyOwner(profile, OWNER).controller()).isEqualTo(profile.getId());
        assertThat(UserProfileQuery.historyOwner(profile, ADMIN).controller()).isNull();
        OperativeCaller impostor = new OperativeCaller("syn-owner", Set.of("HANDLER"), ISSUER, "sub-other-identity", null);
        assertThat(UserProfileQuery.historyOwner(profile, impostor).controller())
                .as("the same user name of another identity controls nothing").isNull();
    }

    // --- reading ---------------------------------------------------------------------------------------------------

    @Test
    void aPublicProfileIsVisibleToEveryone() {
        UserProfile profile = stored(profile("syn-owner", true));

        assertThat(service.get(profile.getId(), OperativeCaller.anonymous())).isSameAs(profile);
        assertThat(service.get(profile.getId(), OTHER)).isSameAs(profile);
    }

    @Test
    void aPrivateProfileIsVisibleToItsOwnerJudgesAndAdminsOnlyAndHiddenAsMissingFromOthers() {
        UserProfile profile = stored(profile("syn-owner", false));

        assertThat(service.get(profile.getId(), OWNER)).isSameAs(profile);
        assertThat(service.get(profile.getId(), JUDGE)).isSameAs(profile);
        assertThat(service.get(profile.getId(), ADMIN)).isSameAs(profile);
        for (OperativeCaller denied : List.of(OperativeCaller.anonymous(), OTHER, ORGA)) {
            assertThatThrownBy(() -> service.get(profile.getId(), denied))
                    .isInstanceOf(UserProfileNotFoundException.class);
        }
    }

    @Test
    void aDeactivatedPublicProfileIsHiddenFromOtherUsers() {
        UserProfile profile = stored(profile("syn-owner", true).delete(CLOCK));

        assertThat(service.get(profile.getId(), OWNER)).isSameAs(profile);
        assertThat(service.get(profile.getId(), JUDGE)).isSameAs(profile);
        assertThatThrownBy(() -> service.get(profile.getId(), OperativeCaller.anonymous()))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> service.get(profile.getId(), ORGA))
                .isInstanceOf(UserProfileNotFoundException.class);
    }

    @Test
    void aHiddenProfileIsChangedByNobodyWhoMayNotSeeIt() {
        UserProfile profile = stored(profile("syn-owner", false));

        service.delete(profile.getId(), ORGA);
        assertThatThrownBy(() -> service.restore(profile.getId(), OTHER))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> service.blacklisted(profile.getId(), OperativeCaller.anonymous()))
                .isInstanceOf(UserProfileNotFoundException.class);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void anUnknownProfileIsNotFound() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> service.get(id, ADMIN)).isInstanceOf(UserProfileNotFoundException.class)
                .hasMessageContaining(id.toString());
    }

    @Test
    void theOwnProfileIsFoundByTheImmutableIdentity() {
        UserProfile profile = profile("syn-owner", false);
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(profile));

        assertThat(service.findOwn(OWNER)).contains(profile);
        assertThat(service.findOwn(OperativeCaller.anonymous())).isEmpty();
        assertThat(service.findOwn(new OperativeCaller("syn-owner", Set.of("HANDLER"))))
                .as("the user name alone decides nothing").isEmpty();
        assertThat(service.findOwn(new OperativeCaller("syn-owner", Set.of(), ISSUER, null, null))).isEmpty();
    }

    @Test
    void theSameUserNameOfAnotherIdentityOwnsNothing() {
        UserProfile profile = stored(profile("syn-owner", false));
        OperativeCaller impostor = new OperativeCaller("syn-owner", Set.of("HANDLER"), ISSUER, "sub-other-identity", null);

        assertThatThrownBy(() -> service.get(profile.getId(), impostor))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> service.update(profile.getId(), new UserProfileChanges(3, "Hijacked", true, null),
                null, impostor)).isInstanceOf(UserProfileNotFoundException.class);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void theListFollowsTheVisibilityOfTheCaller() {
        Page<UserProfile> page = new Page<>(List.of(), 0, 10, 0);
        when(persistence.find(any(), eq(FIRST))).thenReturn(page);

        assertThat(service.list(UserProfileFilter.all(), FIRST, OperativeCaller.anonymous())).isSameAs(page);
        service.list(new UserProfileFilter(UserRole.COMMANDER, false), FIRST, OWNER);
        service.list(new UserProfileFilter(null, true), FIRST, JUDGE);
        service.list(UserProfileFilter.all(), FIRST, ORGA);

        verify(persistence).find(new UserProfileSearch(null, false, null, null, false), FIRST);
        verify(persistence).find(new UserProfileSearch(UserRole.COMMANDER, false, ISSUER, "sub-syn-owner", false),
                FIRST);
        verify(persistence).find(new UserProfileSearch(null, true, ISSUER, "sub-syn-judge", true), FIRST);
        verify(persistence).find(new UserProfileSearch(null, false, ISSUER, "sub-syn-orga", false), FIRST);
    }

    @Test
    void onlyJudgesAndAdminsListDeactivatedProfiles() {
        UserProfileFilter withDeleted = new UserProfileFilter(null, true);

        for (OperativeCaller denied : List.of(OperativeCaller.anonymous(), OWNER, ORGA)) {
            assertThatThrownBy(() -> service.list(withDeleted, FIRST, denied))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verify(persistence, never()).find(any(), any());
    }

    @Test
    void theBlacklistIsReadByTheManagersOfTheProfileOnly() {
        UserProfile blocked = profile("syn-blocked", false);
        UserProfile other = profile("syn-a-other", false);
        UserProfile profile = stored(profile("syn-owner", false)
                .withDetails("Owner", false, Set.of(blocked.getId(), other.getId()), CLOCK));
        when(persistence.findAllById(profile.getBlacklist())).thenReturn(List.of(blocked, other));

        assertThat(service.blacklisted(profile.getId(), JUDGE)).containsExactly(
                new BlacklistEntry(other.getId(), other.getName()), new BlacklistEntry(blocked.getId(), blocked.getName()));
        assertThat(service.blacklisted(profile.getId(), OWNER))
                .as("the owner sees the names of visible profiles only")
                .extracting(BlacklistEntry::name).containsOnlyNulls();
        assertThatThrownBy(() -> service.blacklisted(profile.getId(), ORGA))
                .isInstanceOf(UserProfileNotFoundException.class);
    }

    @Test
    void theCandidatesAreTheVisibleProfilesAndTheBlockedOnesWithoutTheProfileItself() {
        UserProfile blocked = profile("syn-hidden", false);
        UserProfile visible = profile("syn-visible", true);
        UserProfile unnamed = profile("syn-unnamed", true).toBuilder().name(null).build();
        UserProfile profile = stored(profile("syn-owner", false).withDetails("Owner", false, Set.of(blocked.getId()),
                CLOCK));
        when(persistence.findAll(new UserProfileSearch(null, false, ISSUER, "sub-syn-owner", false)))
                .thenReturn(List.of(visible, profile, unnamed));
        when(persistence.findAllById(Set.of(blocked.getId()))).thenReturn(List.of(blocked));

        assertThat(service.blacklistCandidates(profile.getId(), OWNER)).containsExactly(
                new BlacklistEntry(unnamed.getId(), null), new BlacklistEntry(visible.getId(), visible.getName()),
                new BlacklistEntry(blocked.getId(), null));

        when(persistence.findAll(new UserProfileSearch(null, true, ISSUER, "sub-syn-admin", false)))
                .thenReturn(List.of());
        assertThat(service.blacklistCandidates(profile.getId(), ADMIN))
                .containsExactly(new BlacklistEntry(blocked.getId(), blocked.getName()));
        assertThatThrownBy(() -> service.blacklistCandidates(profile.getId(), OTHER))
                .isInstanceOf(UserProfileNotFoundException.class);
    }

    // --- editing ---------------------------------------------------------------------------------------------------

    @Test
    void theOwnerChangesNameVisibilityAndBlacklistButNeverTheRoles() {
        UserProfile blocked = profile("syn-blocked", true);
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        when(persistence.findAllById(Set.of(blocked.getId()))).thenReturn(List.of(blocked));
        saveReturnsTheProfile();

        UserProfile result = service.update(profile.getId(),
                new UserProfileChanges(3, "SYN Renamed", true, Set.of(blocked.getId())), null, OWNER);

        assertThat(result.getName()).isEqualTo("SYN Renamed");
        assertThat(result.isPubliclyVisible()).isTrue();
        assertThat(result.getBlacklist()).containsExactly(blocked.getId());
        assertThat(result.getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER);
        HistoryEntry entry = savedEntry().getValue();
        assertThat(entry.getData()).isEqualTo("Modified user-profile");
        assertThat(entry.getCreator()).isEqualTo(profileIdOf("syn-owner"));
        assertThat(entry.getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.USER_PROFILE);
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aProfileTheCallerMayNotSeeIsRejectedLikeAnUnknownOneUnlessItIsBlockedAlready() {
        UserProfile hidden = profile("syn-hidden", false);
        UserProfile formerlyBlocked = profile("syn-former", false);
        UserProfile profile = stored(profile("syn-owner", false)
                .withDetails("Owner", false, Set.of(formerlyBlocked.getId()), CLOCK));
        when(persistence.findAllById(anyCollection())).thenReturn(List.of(hidden, formerlyBlocked));

        assertThatThrownBy(() -> service.update(profile.getId(), new UserProfileChanges(3, "Owner", false,
                Set.of(hidden.getId(), formerlyBlocked.getId())), null, OWNER))
                .isInstanceOfSatisfying(InvalidUserProfileException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("blacklist", UserProfilePolicy.UNKNOWN_USER, hidden.getId())));
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void judgesAndAdminsEditOtherProfilesWithTheirOwnHistoryText() {
        UserProfile profile = stored(profile("syn-owner", false));
        when(persistence.findAllById(Set.of())).thenReturn(List.of());
        saveReturnsTheProfile();

        service.update(profile.getId(), new UserProfileChanges(null, "By judge", false, null), " Corrected. ", JUDGE);

        assertThat(savedEntry().getValue().getData()).isEqualTo("Corrected.");
    }

    @Test
    void otherUsersAndOrgasMayNotEditAProfile() {
        UserProfile profile = profile("syn-owner", true);
        when(persistence.findById(profile.getId())).thenReturn(Optional.of(profile));
        UserProfileChanges changes = new UserProfileChanges(3, "Hijacked", true, Set.of());

        for (OperativeCaller denied : List.of(OperativeCaller.anonymous(), OTHER, ORGA)) {
            assertThatThrownBy(() -> service.update(profile.getId(), changes, null, denied))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void aConcurrentChangeIsRefused() {
        UserProfile profile = stored(profile("syn-owner", false));

        assertThatThrownBy(() -> service.update(profile.getId(), new UserProfileChanges(2, "Late", false, Set.of()),
                null, OWNER))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, conflict -> {
                    assertThat(conflict.getType()).isEqualTo(HistoryOwnerType.USER_PROFILE);
                    assertThat(conflict.getId()).isEqualTo(profile.getId());
                });
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void invalidChangesAreRejectedWithAllViolations() {
        UserProfile profile = stored(profile("syn-owner", false));
        UUID unknown = UUID.randomUUID();
        when(persistence.findAllById(anyCollection())).thenReturn(List.of(profile));

        assertThatThrownBy(() -> service.update(profile.getId(),
                new UserProfileChanges(3, " ", false, Set.of(profile.getId(), unknown)), "x".repeat(5001), OWNER))
                .isInstanceOfSatisfying(InvalidUserProfileException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("name", Violation.REQUIRED),
                                Violation.of("blacklist", UserProfilePolicy.BLACKLIST_SELF),
                                Violation.of("blacklist", UserProfilePolicy.UNKNOWN_USER, unknown),
                                Violation.of("historyEntry", Violation.LENGTH, 1, HistoryEntry.MAX_DATA_LENGTH)));
        verify(persistence, never()).save(any(), any());
    }

    // --- deactivating and restoring --------------------------------------------------------------------------------

    @Test
    void theOwnerDeactivatesTheProfileAndTheRolesStay() {
        UserProfile profile = stored(profile("syn-owner", true, UserRole.JUDGE));

        service.delete(profile.getId(), OWNER);

        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(saved.capture(), entry.capture());
        assertThat(saved.getValue().isDeleted()).isTrue();
        assertThat(saved.getValue().getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.JUDGE);
        assertThat(entry.getValue().getData()).isEqualTo("Deleted user-profile");
        verifyNoInteractions(identityProvider);
    }

    @Test
    void deactivatingAMissingOrDeactivatedProfileChangesNothing() {
        UUID missing = UUID.randomUUID();
        when(persistence.findById(missing)).thenReturn(Optional.empty());
        UserProfile deleted = stored(profile("syn-owner", true).delete(CLOCK));

        service.delete(missing, JUDGE);
        service.delete(deleted.getId(), ADMIN);

        verify(persistence, never()).save(any(), any());
    }

    @Test
    void otherUsersMayNotDeactivateAProfile() {
        UserProfile profile = stored(profile("syn-owner", true));

        assertThatThrownBy(() -> service.delete(profile.getId(), ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void theOwnerRestoresTheDeactivatedProfile() {
        UserProfile profile = stored(profile("syn-owner", true).delete(CLOCK));
        saveReturnsTheProfile();

        UserProfile result = service.restore(profile.getId(), OWNER);

        assertThat(result.isDeleted()).isFalse();
        assertThat(savedEntry().getValue().getData()).isEqualTo("Restored user-profile");
    }

    @Test
    void restoringAnActiveProfileChangesNothingAndAMissingOneIsNotFound() {
        UserProfile profile = stored(profile("syn-owner", true));

        assertThat(service.restore(profile.getId(), JUDGE)).isSameAs(profile);
        assertThatThrownBy(() -> service.restore(UUID.randomUUID(), JUDGE))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> service.restore(profile.getId(), OTHER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any(), any());
    }

    // --- role change ------------------------------------------------------------------------------------------------

    @Test
    void anAdminChangesTheRolesAtTheIdentityProviderFirst() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        when(identityProvider.replaceRoles(profile.getSubject(), Set.of(UserRole.HANDLER, UserRole.JUDGE)))
                .thenReturn(Set.of(UserRole.HANDLER, UserRole.COMMANDER));
        saveReturnsTheProfile();

        UserProfile result = service.changeRoles(profile.getId(), Set.of(UserRole.HANDLER, UserRole.JUDGE), 3, null,
                ADMIN);

        assertThat(result.getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.JUDGE);
        HistoryEntry entry = savedEntry().getValue();
        assertThat(entry.getData()).isEqualTo("Changed roles: granted JUDGE; revoked COMMANDER");
        assertThat(entry.getCreator()).isEqualTo(profileIdOf("syn-admin"));
    }

    @Test
    void theHistoryTextOfARoleChangeMayBeTheTextOfTheAdmin() {
        UserProfile profile = stored(profile("syn-owner", false));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(Set.of(UserRole.HANDLER));
        saveReturnsTheProfile();

        service.changeRoles(profile.getId(), Set.of(UserRole.HANDLER, UserRole.ORGA, UserRole.ADMIN), null,
                "Elected as organiser.", ADMIN);

        assertThat(savedEntry().getValue().getData()).isEqualTo("Elected as organiser.");
    }

    @Test
    void aBlankHistoryTextOfARoleChangeSelectsTheDefaultText() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.ORGA));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(Set.of(UserRole.HANDLER, UserRole.ORGA));
        saveReturnsTheProfile();

        service.changeRoles(profile.getId(), Set.of(UserRole.HANDLER), null, "  ", ADMIN);

        assertThat(savedEntry().getValue().getData()).isEqualTo("Changed roles: granted none; revoked ORGA");
    }

    @Test
    void onlyAdminsGrantTheRoleAdmin() {
        UserProfile target = stored(profile("syn-target", true));
        for (OperativeCaller denied : List.of(OperativeCaller.anonymous(), OWNER, ORGA, JUDGE)) {
            assertThatThrownBy(() -> service.changeRoles(target.getId(), Set.of(UserRole.HANDLER, UserRole.ADMIN),
                    null, null, denied)).isInstanceOf(OperativeAccessDeniedException.class);
        }
        verifyNoInteractions(identityProvider);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void aRoleChangeOfAHiddenProfileAnswersLikeAMissingOne() {
        UserProfile hidden = stored(profile("syn-target", false));

        assertThatThrownBy(() -> service.changeRoles(hidden.getId(), Set.of(UserRole.HANDLER, UserRole.JUDGE), 3,
                null, ORGA)).isInstanceOf(UserProfileNotFoundException.class);
        verifyNoInteractions(identityProvider);
    }

    @Test
    void anOrgaAppointsAndRemovesJudgesOfOtherProfiles() {
        UserProfile target = stored(profile("syn-target", true));
        UserProfile judge = stored(profile("syn-judge-2", true, UserRole.JUDGE));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(Set.of(UserRole.HANDLER));
        saveReturnsTheProfile();

        assertThat(service.changeRoles(target.getId(), Set.of(UserRole.HANDLER, UserRole.JUDGE), 3, null, ORGA)
                .getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.JUDGE);
        assertThat(service.changeRoles(judge.getId(), Set.of(UserRole.HANDLER), 3, null, ORGA).getRoles())
                .containsExactly(UserRole.HANDLER);
        verify(identityProvider).replaceRoles(target.getSubject(), Set.of(UserRole.HANDLER, UserRole.JUDGE));
        verify(identityProvider).replaceRoles(judge.getSubject(), Set.of(UserRole.HANDLER));
    }

    @Test
    void anOrgaAppointsNeitherOrgasNorAdminsNorItself() {
        UserProfile target = stored(profile("syn-target", true));
        UserProfile own = stored(profile("syn-orga", false, UserRole.ORGA));

        assertThatThrownBy(() -> service.changeRoles(target.getId(), Set.of(UserRole.HANDLER, UserRole.ORGA), 3,
                null, ORGA)).isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.changeRoles(target.getId(), Set.of(UserRole.HANDLER, UserRole.ADMIN), 3,
                null, ORGA)).isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.changeRoles(target.getId(), Set.of(UserRole.HANDLER, UserRole.COMMANDER), 3,
                null, ORGA)).isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.changeRoles(own.getId(),
                Set.of(UserRole.HANDLER, UserRole.ORGA, UserRole.JUDGE), 3, null, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(identityProvider);
    }

    @Test
    void anOrgaRemovesNoOtherRoleThanJudge() {
        UserProfile target = stored(profile("syn-target", true, UserRole.COMMANDER));

        assertThatThrownBy(() -> service.changeRoles(target.getId(), Set.of(UserRole.HANDLER), 3, null, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aJudgeAppointsNobody() {
        UserProfile target = stored(profile("syn-target", true));

        assertThatThrownBy(() -> service.changeRoles(target.getId(), Set.of(UserRole.HANDLER, UserRole.JUDGE), 3,
                null, JUDGE)).isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aMissingProfileOfARoleChangeIsNotFound() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> service.changeRoles(id, Set.of(UserRole.HANDLER), 3, null, ADMIN))
                .isInstanceOf(UserProfileNotFoundException.class);
    }

    // --- self-service and resignation ---------------------------------------------------------------------------

    @Test
    void theOwnerAddsAndRemovesTheRoleCommander() {
        UserProfile own = stored(profile("syn-owner", false, UserRole.JUDGE));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(Set.of(UserRole.HANDLER, UserRole.JUDGE));
        saveReturnsTheProfile();

        UserProfile result = service.changeOwnRoles(own.getId(), Set.of(UserRole.HANDLER, UserRole.COMMANDER), 3,
                OWNER);

        assertThat(result.getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER, UserRole.JUDGE);
        verify(identityProvider).replaceRoles(own.getSubject(),
                Set.of(UserRole.HANDLER, UserRole.COMMANDER, UserRole.JUDGE));
        HistoryEntry entry = savedEntry().getValue();
        assertThat(entry.getData()).isEqualTo("Changed roles: granted COMMANDER; revoked none");
        assertThat(entry.getCreator()).isEqualTo(profileIdOf("syn-owner"));
    }

    @Test
    void theOwnerRemovesTheRoleCommanderAndKeepsTheOtherRoles() {
        UserProfile own = stored(profile("syn-owner", false, UserRole.COMMANDER, UserRole.ORGA));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(own.getRoles());
        saveReturnsTheProfile();

        assertThat(service.changeOwnRoles(own.getId(), Set.of(UserRole.HANDLER), null, OWNER).getRoles())
                .containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.ORGA);
    }

    @Test
    void theSelfServiceNeverGrantsJudgeOrgaOrAdmin() {
        UserProfile own = stored(profile("syn-owner", false));
        for (UserRole role : List.of(UserRole.JUDGE, UserRole.ORGA, UserRole.ADMIN)) {
            assertThatThrownBy(() -> service.changeOwnRoles(own.getId(), Set.of(UserRole.HANDLER, role), 3, OWNER))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verifyNoInteractions(identityProvider);
    }

    @Test
    void theSelfServiceRemovesTheRoleHandlerLikeCommander() {
        UserProfile own = stored(profile("syn-owner", false, UserRole.COMMANDER, UserRole.JUDGE));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(own.getRoles());
        saveReturnsTheProfile();

        assertThat(service.changeOwnRoles(own.getId(), null, 3, OWNER).getRoles()).containsExactly(UserRole.JUDGE);
        verify(identityProvider).replaceRoles(own.getSubject(), Set.of(UserRole.JUDGE));
        assertThat(savedEntry().getValue().getData())
                .isEqualTo("Changed roles: granted none; revoked HANDLER, COMMANDER");
    }

    @Test
    void theSelfServiceIgnoresMissingEntriesAndUnchangedRolesCallNobody() {
        UserProfile own = stored(profile("syn-owner", false, UserRole.COMMANDER));
        Set<UserRole> requested = new HashSet<>(Arrays.asList(UserRole.HANDLER, UserRole.COMMANDER, null));

        assertThat(service.changeOwnRoles(own.getId(), requested, 3, OWNER)).isSameAs(own);
        verifyNoInteractions(identityProvider);
    }

    @Test
    void onlyTheOwnerUsesTheSelfService() {
        UserProfile visible = stored(profile("syn-target", true));
        UserProfile hidden = stored(profile("syn-hidden", false));

        assertThatThrownBy(() -> service.changeOwnRoles(visible.getId(), Set.of(UserRole.HANDLER), 3, ADMIN))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.changeOwnRoles(hidden.getId(), Set.of(UserRole.HANDLER), 3, OTHER))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> service.resign(visible.getId(), UserRole.JUDGE, 3, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aConcurrentSelfServiceChangeIsRefused() {
        UserProfile own = stored(profile("syn-owner", false));

        assertThatThrownBy(() -> service.changeOwnRoles(own.getId(), Set.of(UserRole.HANDLER), 1, OWNER))
                .isInstanceOf(ConcurrentChangeException.class);
        assertThatThrownBy(() -> service.resign(own.getId(), UserRole.JUDGE, 1, OWNER))
                .isInstanceOf(ConcurrentChangeException.class);
    }

    @Test
    void aJudgeResignsTheRoleJudge() {
        UserProfile own = stored(profile("syn-judge", false, UserRole.JUDGE, UserRole.COMMANDER));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(own.getRoles());
        saveReturnsTheProfile();

        UserProfile result = service.resign(own.getId(), UserRole.JUDGE, 3, JUDGE);

        assertThat(result.getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER);
        verify(identityProvider).replaceRoles(own.getSubject(), Set.of(UserRole.HANDLER, UserRole.COMMANDER));
        assertThat(savedEntry().getValue().getData()).isEqualTo("Resigned the role JUDGE");
    }

    @Test
    void anOrgaResignsTheRoleOrga() {
        UserProfile own = stored(profile("syn-orga", false, UserRole.ORGA));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(own.getRoles());
        saveReturnsTheProfile();

        assertThat(service.resign(own.getId(), UserRole.ORGA, null, ORGA).getRoles())
                .containsExactly(UserRole.HANDLER);
    }

    @Test
    void onlyJudgeAndOrgaAreResigned() {
        UserProfile own = stored(profile("syn-owner", false, UserRole.COMMANDER));
        for (UserRole role : Arrays.asList(UserRole.HANDLER, UserRole.COMMANDER, UserRole.ADMIN, null)) {
            assertThatThrownBy(() -> service.resign(own.getId(), role, 3, OWNER))
                    .isInstanceOfSatisfying(InvalidUserProfileException.class, invalid ->
                            assertThat(invalid.violationCodes()).containsExactly(
                                    Violation.of("role", UserProfilePolicy.RESIGN_ROLE)));
        }
        verifyNoInteractions(identityProvider);
    }

    @Test
    void resigningARoleThatTheProfileDoesNotHoldIsRejected() {
        UserProfile own = stored(profile("syn-owner", false));

        assertThatThrownBy(() -> service.resign(own.getId(), UserRole.JUDGE, 3, OWNER))
                .isInstanceOfSatisfying(InvalidUserProfileException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("role", UserProfilePolicy.ROLE_NOT_HELD, "JUDGE")));
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aFailedSaveOfAResignationSetsTheRolesAtTheIdentityProviderBack() {
        UserProfile own = stored(profile("syn-judge", false, UserRole.JUDGE));
        when(identityProvider.replaceRoles(own.getSubject(), Set.of(UserRole.HANDLER))).thenReturn(own.getRoles());
        when(persistence.save(any(), any())).thenThrow(new IllegalStateException("database down"));

        assertThatThrownBy(() -> service.resign(own.getId(), UserRole.JUDGE, 3, JUDGE))
                .isInstanceOf(IllegalStateException.class);
        verify(identityProvider).replaceRoles(own.getSubject(), own.getRoles());
    }

    @Test
    void anAdminRemovesTheRoleHandlerButNamesTheRoles() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(profile.getRoles());
        saveReturnsTheProfile();

        assertThat(service.changeRoles(profile.getId(), Set.of(UserRole.COMMANDER), 3, null, ADMIN).getRoles())
                .containsExactly(UserRole.COMMANDER);
        assertThatThrownBy(() -> service.changeRoles(profile.getId(), null, 3, null, ADMIN))
                .isInstanceOfSatisfying(InvalidUserProfileException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("roles", Violation.REQUIRED)));
    }

    @Test
    void anAdminDoesNotRemoveTheAdminRoleFromTheOwnProfile() {
        UserProfile own = stored(profile("syn-admin", false, UserRole.ADMIN));

        assertThatThrownBy(() -> service.changeRoles(own.getId(), Set.of(UserRole.HANDLER), 3, null, ADMIN))
                .isInstanceOfSatisfying(InvalidUserProfileException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("roles", UserProfilePolicy.OWN_ADMIN_ROLE)));
        assertThatThrownBy(() -> service.changeRoles(own.getId(), null, 3, null, ADMIN))
                .isInstanceOfSatisfying(InvalidUserProfileException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("roles", Violation.REQUIRED),
                                Violation.of("roles", UserProfilePolicy.OWN_ADMIN_ROLE)));
        verifyNoInteractions(identityProvider);
    }

    @Test
    void anAdminMayChangeOtherRolesOfTheOwnProfile() {
        UserProfile ownWithoutAdmin = stored(profile("syn-admin", false));
        UserProfile ownAdmin = stored(profile("syn-admin", false, UserRole.ADMIN));
        when(identityProvider.replaceRoles(any(), any())).thenReturn(Set.of(UserRole.HANDLER));
        saveReturnsTheProfile();

        assertThat(service.changeRoles(ownWithoutAdmin.getId(), Set.of(UserRole.HANDLER, UserRole.JUDGE), 3, null,
                ADMIN).getRoles()).contains(UserRole.JUDGE);
        assertThat(service.changeRoles(ownAdmin.getId(), Set.of(UserRole.HANDLER, UserRole.ADMIN, UserRole.ORGA), 3,
                null, ADMIN).getRoles()).contains(UserRole.ORGA, UserRole.ADMIN);
    }

    @Test
    void unchangedRolesCallNobody() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.ORGA));

        assertThat(service.changeRoles(profile.getId(), Set.of(UserRole.HANDLER, UserRole.ORGA), 3, " ", ADMIN))
                .isSameAs(profile);
        verifyNoInteractions(identityProvider);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void aConcurrentChangeOfTheRolesIsRefused() {
        UserProfile profile = stored(profile("syn-owner", false));

        assertThatThrownBy(() -> service.changeRoles(profile.getId(), Set.of(UserRole.HANDLER), 1, null, ADMIN))
                .isInstanceOf(ConcurrentChangeException.class);
        verifyNoInteractions(identityProvider);
    }

    @Test
    void anUnavailableIdentityProviderChangesNothing() {
        UserProfile profile = stored(profile("syn-owner", false));
        when(identityProvider.replaceRoles(any(), any()))
                .thenThrow(new IdentityProviderUnavailableException("not reachable"));

        assertThatThrownBy(() -> service.changeRoles(profile.getId(), Set.of(UserRole.HANDLER, UserRole.JUDGE), 3,
                null, ADMIN)).isInstanceOf(IdentityProviderUnavailableException.class);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void aFailedSaveSetsTheRolesAtTheIdentityProviderBack() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        Set<UserRole> before = Set.of(UserRole.HANDLER, UserRole.COMMANDER);
        when(identityProvider.replaceRoles(profile.getSubject(), Set.of(UserRole.HANDLER))).thenReturn(before);
        when(persistence.save(any(), any())).thenThrow(new IllegalStateException("database down"));

        assertThatThrownBy(() -> service.changeRoles(profile.getId(), Set.of(UserRole.HANDLER), 3, null, ADMIN))
                .isInstanceOf(IllegalStateException.class);

        verify(identityProvider).replaceRoles(profile.getSubject(), before);
    }

    @Test
    void aFailedCompensationIsLoggedAndTheFailureOfTheSaveWins() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        Set<UserRole> before = Set.of(UserRole.HANDLER, UserRole.COMMANDER);
        when(identityProvider.replaceRoles(profile.getSubject(), Set.of(UserRole.HANDLER))).thenReturn(before);
        when(identityProvider.replaceRoles(profile.getSubject(), before))
                .thenThrow(new IdentityProviderUnavailableException("gone"));
        when(persistence.save(any(), any())).thenThrow(new IllegalStateException("database down"));

        assertThatThrownBy(() -> service.changeRoles(profile.getId(), Set.of(UserRole.HANDLER), 3, null, ADMIN))
                .isInstanceOf(IllegalStateException.class).hasMessage("database down");
    }

    // --- role reload ------------------------------------------------------------------------------------------------

    @Test
    void judgesAndAdminsReloadTheRolesFromTheIdentityProvider() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        when(identityProvider.roles(profile.getSubject())).thenReturn(Set.of(UserRole.ORGA));
        saveReturnsTheProfile();

        UserProfile result = service.reloadRoles(profile.getId(), JUDGE);

        // The role HANDLER is no fixed role: the reload takes exactly the roles of the identity provider.
        assertThat(result.getRoles()).containsExactly(UserRole.ORGA);
        assertThat(savedEntry().getValue().getData())
                .isEqualTo("Reloaded roles from the identity provider: granted ORGA; revoked HANDLER, COMMANDER");
    }

    @Test
    void aReloadRevokesRolesThatTheIdentityProviderNoLongerHas() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        when(identityProvider.roles(profile.getSubject())).thenReturn(Set.of());
        saveReturnsTheProfile();

        assertThat(service.reloadRoles(profile.getId(), ADMIN).getRoles()).isEmpty();
        assertThat(savedEntry().getValue().getData())
                .isEqualTo("Reloaded roles from the identity provider: granted none; revoked HANDLER, COMMANDER");
    }

    @Test
    void reloadingMatchingRolesStoresNothing() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.ORGA));
        when(identityProvider.roles(profile.getSubject())).thenReturn(Set.of(UserRole.HANDLER, UserRole.ORGA));

        assertThat(service.reloadRoles(profile.getId(), ADMIN)).isSameAs(profile);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void onlyJudgesAndAdminsReloadRoles() {
        for (OperativeCaller denied : List.of(OperativeCaller.anonymous(), OWNER, ORGA)) {
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> service.reloadRoles(id, denied))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aFailedReloadChangesNothing() {
        UserProfile profile = stored(profile("syn-owner", false));
        when(identityProvider.roles(profile.getSubject())).thenThrow(new IdentityProviderUnavailableException("x"));

        assertThatThrownBy(() -> service.reloadRoles(profile.getId(), ADMIN))
                .isInstanceOf(IdentityProviderUnavailableException.class);
        verify(persistence, never()).save(any(), any());
    }

    // --- login ------------------------------------------------------------------------------------------------------

    private static LoginIdentity login(final String userName, final String name, final String email,
                                       final String... roles) {
        return new LoginIdentity(ISSUER, "sub-syn-owner", userName, name, email, Set.of(roles));
    }

    @Test
    void theFirstLoginCreatesTheProfileWithTheRolesOfTheToken() {
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.empty());
        saveReturnsTheProfile();

        SignedIn signedIn = service.signIn(login("syn-owner", "SYN Owner", "owner@example.invalid",
                "HANDLER", "COMMANDER", "PLAYER"));

        assertThat(signedIn.roles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER);
        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(saved.capture(), entry.capture());
        UserProfile created = saved.getValue();
        assertThat(signedIn.profileId()).isEqualTo(created.getId());
        assertThat(created.getIssuer()).isEqualTo(ISSUER);
        assertThat(created.getSubject()).isEqualTo("sub-syn-owner");
        assertThat(created.getUserName()).isEqualTo("syn-owner");
        assertThat(created.getName()).isEqualTo("SYN Owner");
        assertThat(created.getEmail()).isEqualTo("owner@example.invalid");
        assertThat(created.isPubliclyVisible()).isFalse();
        assertThat(created.getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER);
        assertThat(entry.getValue().getData()).isEqualTo("Created user-profile");
        assertThat(entry.getValue().getCreator()).as("the new profile writes its own entry")
                .isEqualTo(created.getId());
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aLoginWithoutTheBaseRoleGrantsItAtTheIdentityProvider() {
        when(persistence.findByIdentity(any(), any())).thenReturn(Optional.empty());
        saveReturnsTheProfile();

        SignedIn signedIn = service.signIn(login("syn-owner", null, null, "ORGA"));

        assertThat(signedIn.roles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.ORGA);
        verify(identityProvider).grant("sub-syn-owner", UserRole.HANDLER);
        verify(identityProvider, never()).replaceRoles(any(), any());
    }

    @Test
    void aLaterLoginNeverAddsTheRoleHandlerAgain() {
        // The owner removed the role HANDLER; the group is gone at the identity provider, so the token lacks it.
        UserProfile profile = profile("syn-owner", true, UserRole.COMMANDER).withRoles(Set.of(UserRole.COMMANDER),
                CLOCK);
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(profile));
        when(persistence.findByUserName("syn-owner")).thenReturn(Optional.of(profile));

        SignedIn signedIn = service.signIn(login("syn-owner", null, null, "COMMANDER"));

        assertThat(signedIn.roles()).containsExactly(UserRole.COMMANDER);
        verify(persistence, never()).save(any(), any());
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aLaterLoginTakesAwayTheRoleHandlerThatTheTokenLacks() {
        UserProfile profile = profile("syn-owner", true, UserRole.ORGA);
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(profile));
        saveReturnsTheProfile();

        assertThat(service.signIn(login("syn-owner", null, null, "ORGA")).roles()).containsExactly(UserRole.ORGA);
        assertThat(savedEntry().getValue().getData())
                .isEqualTo("Synchronised roles with the identity provider: granted none; revoked HANDLER");
        verifyNoInteractions(identityProvider);
    }

    @Test
    void anUnavailableIdentityProviderDoesNotStopTheLogin() {
        when(persistence.findByIdentity(any(), any())).thenReturn(Optional.empty());
        saveReturnsTheProfile();
        doThrow(new IdentityProviderUnavailableException("not configured"))
                .when(identityProvider).grant(anyString(), any());

        assertThat(service.signIn(login("syn-owner", null, null)).roles()).containsExactly(UserRole.HANDLER);
    }

    @Test
    void tooLongNamesAreCutAndTooLongEmailAddressesAreDropped() {
        when(persistence.findByIdentity(any(), any())).thenReturn(Optional.empty());
        saveReturnsTheProfile();

        service.signIn(login("syn-owner", "n".repeat(150), "e".repeat(300), "HANDLER"));

        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        verify(persistence).save(saved.capture(), any());
        assertThat(saved.getValue().getName()).hasSize(UserProfilePolicy.NAME_MAX_LENGTH);
        assertThat(saved.getValue().getEmail()).isNull();
    }

    @Test
    void aLoginWithAUserNameOfAnotherIdentityIsRefused() {
        UserProfile holder = profile("syn-owner", true).toBuilder().subject("sub-former-holder").build();
        when(persistence.findByUserName("syn-owner")).thenReturn(Optional.of(holder));

        assertThatThrownBy(() -> service.signIn(login("syn-owner", null, null, "HANDLER", "ADMIN")))
                .isInstanceOf(UserNameTakenException.class).hasMessageNotContaining("syn-owner");
        UserProfile otherIssuer = profile("syn-owner", true).toBuilder().issuer("https://other.example.invalid").build();
        when(persistence.findByUserName("syn-owner")).thenReturn(Optional.of(otherIssuer));
        assertThatThrownBy(() -> service.signIn(login("syn-owner", null, null, "HANDLER")))
                .isInstanceOf(UserNameTakenException.class);
        verify(persistence, never()).save(any(), any());
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aLoginWithTheStoredRolesChangesNothing() {
        UserProfile profile = profile("syn-owner", true, UserRole.JUDGE);
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(profile));
        when(persistence.findByUserName("syn-owner")).thenReturn(Optional.of(profile));

        SignedIn signedIn = service.signIn(login("syn-owner", "Other name", "other@example.invalid", "HANDLER",
                "JUDGE"));

        assertThat(signedIn.profileId()).isEqualTo(profile.getId());
        assertThat(signedIn.roles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.JUDGE);
        verify(persistence, never()).save(any(), any());
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aLoginMirrorsChangedRolesOfTheIdentityProviderIntoTheProfile() {
        UserProfile profile = profile("syn-owner", true, UserRole.JUDGE).delete(CLOCK);
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(profile));
        saveReturnsTheProfile();

        SignedIn signedIn = service.signIn(login("syn-owner", null, null, "HANDLER", "ADMIN"));

        assertThat(signedIn.profileId()).isEqualTo(profile.getId());
        assertThat(signedIn.roles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.ADMIN);
        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(saved.capture(), entry.capture());
        assertThat(saved.getValue().getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.ADMIN);
        assertThat(saved.getValue().isDeleted()).as("a deactivated profile stays deactivated").isTrue();
        assertThat(saved.getValue().getName()).isEqualTo(profile.getName());
        assertThat(entry.getValue().getData())
                .isEqualTo("Synchronised roles with the identity provider: granted ADMIN; revoked JUDGE");
    }

    @Test
    void aLoginRevokesRolesThatTheIdentityProviderTookAway() {
        UserProfile profile = profile("syn-owner", true, UserRole.ORGA);
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(profile));
        saveReturnsTheProfile();

        assertThat(service.signIn(login("syn-owner", null, null, "HANDLER")).roles())
                .containsExactly(UserRole.HANDLER);
        assertThat(savedEntry().getValue().getData())
                .isEqualTo("Synchronised roles with the identity provider: granted none; revoked ORGA");
    }

    @Test
    void aLoginTakesANewUserNameOfTheIdentityProvider() {
        UserProfile profile = profile("syn-owner", true);
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(profile));
        saveReturnsTheProfile();

        service.signIn(login("syn-renamed", null, null, "HANDLER"));

        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(saved.capture(), entry.capture());
        assertThat(saved.getValue().getUserName()).isEqualTo("syn-renamed");
        assertThat(entry.getValue().getData()).isEqualTo("Took the user name of the identity provider");
        assertThat(entry.getValue().getCreator()).isEqualTo(profile.getId());
    }

    @Test
    void aLoginWithANewUserNameAndNewRolesWritesOneEntry() {
        UserProfile profile = profile("syn-owner", true);
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(profile));
        saveReturnsTheProfile();

        service.signIn(login("syn-renamed", null, null, "HANDLER", "COMMANDER"));

        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(persistence).save(saved.capture(), entry.capture());
        assertThat(saved.getValue().getUserName()).isEqualTo("syn-renamed");
        assertThat(saved.getValue().getRoles()).contains(UserRole.COMMANDER);
        assertThat(entry.getValue().getData())
                .isEqualTo("Synchronised roles with the identity provider: granted COMMANDER; revoked none");
    }

    // --- bearer token of the REST API ---------------------------------------------------------------------------------

    @Test
    void aBearerTokenCreatesTheProfileWithoutAskingTheIdentityProvider() {
        when(persistence.findByIdentity(any(), any())).thenReturn(Optional.empty());
        saveReturnsTheProfile();

        SignedIn signedIn = service.signInWithBearerToken(login("syn-owner", "SYN Owner", null, "ORGA"));

        assertThat(signedIn.roles()).as("the REST API takes exactly the roles of the token and grants nothing")
                .containsExactly(UserRole.ORGA);
        ArgumentCaptor<UserProfile> saved = ArgumentCaptor.forClass(UserProfile.class);
        verify(persistence).save(saved.capture(), any());
        assertThat(signedIn.profileId()).isEqualTo(saved.getValue().getId());
        assertThat(saved.getValue().getRoles()).contains(UserRole.ORGA);
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aBearerTokenWithoutTheBaseRoleNeverGrantsItAtTheIdentityProvider() {
        UserProfile profile = profile("syn-owner", true, UserRole.JUDGE);
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(profile));
        when(persistence.findByUserName("syn-owner")).thenReturn(Optional.of(profile));

        SignedIn signedIn = service.signInWithBearerToken(login("syn-owner", null, null, "JUDGE"));

        assertThat(signedIn.profileId()).isEqualTo(profile.getId());
        assertThat(signedIn.roles()).containsExactly(UserRole.JUDGE);
        verify(identityProvider, never()).grant(any(), any());
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aBearerTokenUpdatesTheRolesOfAKnownProfileLikeALogin() {
        UserProfile profile = profile("syn-owner", true, UserRole.JUDGE);
        when(persistence.findByIdentity(ISSUER, "sub-syn-owner")).thenReturn(Optional.of(profile));
        saveReturnsTheProfile();

        SignedIn signedIn = service.signInWithBearerToken(login("syn-owner", null, null, "HANDLER", "ADMIN"));

        assertThat(signedIn.profileId()).isEqualTo(profile.getId());
        assertThat(signedIn.roles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.ADMIN);
        assertThat(savedEntry().getValue().getCreator()).isEqualTo(profile.getId());
        verifyNoInteractions(identityProvider);
    }

    @Test
    void aBearerTokenWithAUserNameOfAnotherIdentityIsRefused() {
        UserProfile holder = profile("syn-owner", true).toBuilder().subject("sub-former-holder").build();
        when(persistence.findByUserName("syn-owner")).thenReturn(Optional.of(holder));

        assertThatThrownBy(() -> service.signInWithBearerToken(login("syn-owner", null, null, "HANDLER")))
                .isInstanceOf(UserNameTakenException.class);
        verify(persistence, never()).save(any(), any());
    }

    // ---- the commander factions ----

    @Test
    void theOwnerChoosesTheCommanderFactionsAndTheChangeWritesAHistoryEntry() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        when(catalog.isKnownFaction("syn-alpha")).thenReturn(true);
        when(catalog.isKnownFaction("syn-beta")).thenReturn(true);
        saveReturnsTheProfile();

        UserProfile result = service.updateCommanderFactions(profile.getId(), Set.of("syn-beta", "syn-alpha"), 3,
                OWNER);

        assertThat(result.getCommanderFactions()).containsExactly("syn-alpha", "syn-beta");
        assertThat(result.getRoles()).isEqualTo(profile.getRoles());
        ArgumentCaptor<HistoryEntry> entry = savedEntry();
        assertThat(entry.getValue().getData()).isEqualTo(
                UserProfileService.COMMANDER_FACTIONS_CHANGED.formatted("[syn-alpha, syn-beta]", "[]"));
        verifyNoInteractions(identityProvider);
    }

    @Test
    void anAdminChangesAndRemovesCommanderFactions() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER).toBuilder()
                .commanderFactions(Set.of("syn-alpha", "syn-gone")).build());
        when(catalog.isKnownFaction("syn-alpha")).thenReturn(true);
        saveReturnsTheProfile();

        UserProfile result = service.updateCommanderFactions(profile.getId(), Set.of("syn-alpha"), null, ADMIN);

        assertThat(result.getCommanderFactions()).containsExactly("syn-alpha");
        assertThat(savedEntry().getValue().getData()).isEqualTo(
                UserProfileService.COMMANDER_FACTIONS_CHANGED.formatted("[]", "[syn-gone]"));
    }

    @Test
    void anUnchangedChoiceWritesNothingAndNullMeansNone() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));

        assertThat(service.updateCommanderFactions(profile.getId(), null, 3, OWNER)).isSameAs(profile);
        assertThat(service.updateCommanderFactions(profile.getId(), Set.of(), 3, OWNER)).isSameAs(profile);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void onlyTheOwnerAndAdminsChangeTheCommanderFactions() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));

        for (OperativeCaller denied : List.of(OperativeCaller.anonymous(), OTHER, ORGA, JUDGE)) {
            assertThatThrownBy(() -> service.updateCommanderFactions(profile.getId(), Set.of("syn-alpha"), 3, denied))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void aProfileWithoutTheCommanderRoleHasNoCommanderFactions() {
        UserProfile profile = stored(profile("syn-owner", false));

        assertThatThrownBy(() -> service.updateCommanderFactions(profile.getId(), Set.of("syn-alpha"), 3, OWNER))
                .isInstanceOf(InvalidUserProfileException.class);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void anUnknownFactionIsRefused() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        when(catalog.isKnownFaction("syn-missing")).thenReturn(false);

        assertThatThrownBy(() -> service.updateCommanderFactions(profile.getId(), Set.of("syn-missing"), 3, OWNER))
                .isInstanceOf(UnknownFactionException.class);
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void aConcurrentChangeOfTheCommanderFactionsIsRefused() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));

        assertThatThrownBy(() -> service.updateCommanderFactions(profile.getId(), Set.of(), 1, OWNER))
                .isInstanceOf(ConcurrentChangeException.class);
    }

    @Test
    void aMissingProfileHasNoCommanderFactions() {
        UUID id = UUID.randomUUID();
        when(persistence.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateCommanderFactions(id, Set.of(), 3, OWNER))
                .isInstanceOf(UserProfileNotFoundException.class);
    }
}
