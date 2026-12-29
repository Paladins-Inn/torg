/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DcisEvent;
import de.paladinsinn.torg.dcis.domain.event.UserProfileDataEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.EventAsserts.assertEvent;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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


    @Mock
    private UserProfilePersistencePort persistence;
    @Mock
    private CatalogReferencePort catalog;

    /** The published domain events; their listeners write the history (ADR-053). */
    private final List<DcisEvent> published = new ArrayList<>();
    private final DcisEventPort events = published::add;
    private UserProfileService service;

    /** A signed-in caller with the OpenID Connect identity of the profiles of {@link #profile}. */
    private static OperativeCaller caller(final String userName, final String... roles) {
        return new OperativeCaller(userName, Set.of(roles), ISSUER, "sub-" + userName, profileIdOf(userName));
    }

    /** The synthetic profile id of the caller of a user name; stable, so the entries name it. */
    private static UUID profileIdOf(final String userName) {
        return UUID.nameUUIDFromBytes(userName.getBytes(StandardCharsets.UTF_8));
    }

    @BeforeEach
    void setUp() {
        service = new UserProfileService(persistence, new UserProfilePolicy(), events, CLOCK, catalog);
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

    /** The change was stored, and its one domain event carries the history entry. */
    private UserProfileDataEvent savedEvent() {
        verify(persistence).save(any());
        assertThat(published).singleElement().isInstanceOf(UserProfileDataEvent.class);
        return (UserProfileDataEvent) published.getFirst();
    }

    private void saveReturnsTheProfile() {
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void theConstructorRejectsMissingCollaborators() {
        UserProfilePolicy policy = new UserProfilePolicy();

        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(null, policy, events, CLOCK, catalog));
        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(persistence, null, events, CLOCK, catalog));
        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(persistence, policy, null, CLOCK, catalog));
        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(persistence, policy, events, null, catalog));
        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(persistence, policy, events, CLOCK, null));
        assertThatNullPointerException().isThrownBy(
                () -> new UserProfileService(persistence, policy, events, CLOCK, catalog, null));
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
    void aLockedPublicProfileIsHiddenFromOtherUsers() {
        UserProfile profile = stored(profile("syn-owner", true).toBuilder()
                .locked(java.time.OffsetDateTime.now(CLOCK)).build());

        assertThat(service.get(profile.getId(), OWNER)).isSameAs(profile);
        assertThatThrownBy(() -> service.get(profile.getId(), OTHER))
                .isInstanceOf(UserProfileNotFoundException.class);
    }

    @Test
    void aHiddenProfileIsChangedByNobodyWhoMayNotSeeIt() {
        UserProfile profile = stored(profile("syn-owner", false));

        assertThatThrownBy(() -> service.updateBlacklist(profile.getId(), Set.of(), null, null, OTHER))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> service.blacklisted(profile.getId(), OperativeCaller.anonymous()))
                .isInstanceOf(UserProfileNotFoundException.class);
        verify(persistence, never()).save(any());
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
        assertThatThrownBy(() -> service.updateBlacklist(profile.getId(), null, null, null, impostor))
                .isInstanceOf(UserProfileNotFoundException.class);
        verify(persistence, never()).save(any());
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
    void theOwnerChangesTheBlacklistButNeverNameVisibilityOrRoles() {
        UserProfile blocked = profile("syn-blocked", true);
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        when(persistence.findAllById(Set.of(blocked.getId()))).thenReturn(List.of(blocked));
        saveReturnsTheProfile();

        UserProfile result = service.updateBlacklist(profile.getId(), Set.of(blocked.getId()), null, null, OWNER);

        assertThat(result.getName()).isEqualTo(profile.getName());
        assertThat(result.isPubliclyVisible()).isFalse();
        assertThat(result.getBlacklist()).containsExactly(blocked.getId());
        assertThat(result.getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER);
        UserProfileDataEvent event = assertEvent(savedEvent(), DcisChange.UPDATED, profileIdOf("syn-owner"), null,
                HistoryEntries.change(UserProfileQuery.historyOwner(result), HistoryAction.MODIFIED));
        assertThat(event.profile()).isSameAs(result);
        assertThat(event.history().entries().getFirst().ownerType()).isEqualTo(HistoryOwnerType.USER_PROFILE);
    }

    @Test
    void aProfileTheCallerMayNotSeeIsRejectedLikeAnUnknownOneUnlessItIsBlockedAlready() {
        UserProfile hidden = profile("syn-hidden", false);
        UserProfile formerlyBlocked = profile("syn-former", false);
        UserProfile profile = stored(profile("syn-owner", false)
                .withDetails("Owner", false, Set.of(formerlyBlocked.getId()), CLOCK));
        when(persistence.findAllById(anyCollection())).thenReturn(List.of(hidden, formerlyBlocked));

        assertThatThrownBy(() -> service.updateBlacklist(profile.getId(),
                Set.of(hidden.getId(), formerlyBlocked.getId()), null, null, OWNER))
                .isInstanceOfSatisfying(InvalidUserProfileException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("blacklist", UserProfilePolicy.UNKNOWN_USER, hidden.getId())));
        verify(persistence, never()).save(any());
    }

    @Test
    void judgesAndAdminsEditOtherProfilesWithTheirOwnHistoryText() {
        UserProfile profile = stored(profile("syn-owner", false));
        when(persistence.findAllById(Set.of())).thenReturn(List.of());
        saveReturnsTheProfile();

        service.updateBlacklist(profile.getId(), null, null, " Corrected. ", JUDGE);

        assertThat(savedEvent().history().text()).as("the recorder strips the text").isEqualTo(" Corrected. ");
    }

    @Test
    void otherUsersAndOrgasMayNotEditABlacklist() {
        UserProfile profile = profile("syn-owner", true);
        when(persistence.findById(profile.getId())).thenReturn(Optional.of(profile));
        for (OperativeCaller denied : List.of(OperativeCaller.anonymous(), OTHER, ORGA)) {
            assertThatThrownBy(() -> service.updateBlacklist(profile.getId(), Set.of(), null, null, denied))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verify(persistence, never()).save(any());
    }

    /** Only what the user changed in the form counts: a removed entry does not come back, an added one stays. */
    @Test
    void theFormOfTheBlacklistKeepsTheChangesOfOthers() {
        UserProfile kept = profile("syn-kept", true);
        UserProfile chosen = profile("syn-chosen", true);
        UUID removedByOthers = UUID.randomUUID();
        UUID removedByTheUser = UUID.randomUUID();
        UserProfile profile = stored(profile("syn-owner", false).toBuilder()
                .blacklist(Set.of(kept.getId(), removedByTheUser)).build());
        when(persistence.findAllById(any())).thenReturn(List.of(kept, chosen));
        saveReturnsTheProfile();

        assertThat(service.updateBlacklist(profile.getId(), Set.of(removedByOthers, chosen.getId()),
                Set.of(removedByOthers, removedByTheUser), null, OWNER).getBlacklist())
                .containsExactlyInAnyOrder(kept.getId(), chosen.getId());
    }

    @Test
    void invalidChangesAreRejectedWithAllViolations() {
        UserProfile profile = stored(profile("syn-owner", false));
        UUID unknown = UUID.randomUUID();
        when(persistence.findAllById(anyCollection())).thenReturn(List.of(profile));

        assertThatThrownBy(() -> service.updateBlacklist(profile.getId(), Set.of(profile.getId(), unknown), null,
                "x".repeat(5001), OWNER))
                .isInstanceOfSatisfying(InvalidUserProfileException.class, invalid ->
                        assertThat(invalid.violationCodes()).containsExactly(
                                Violation.of("blacklist", UserProfilePolicy.BLACKLIST_SELF),
                                Violation.of("blacklist", UserProfilePolicy.UNKNOWN_USER, unknown),
                                Violation.of("historyEntry", Violation.LENGTH, 1, HistoryEntry.MAX_DATA_LENGTH)));
        verify(persistence, never()).save(any());
    }

    // ---- the commander factions ----

    @Test
    void theOwnerChoosesTheCommanderFactionsAndTheChangeWritesAHistoryEntry() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        when(catalog.isKnownFaction("syn-alpha")).thenReturn(true);
        when(catalog.isKnownFaction("syn-beta")).thenReturn(true);
        saveReturnsTheProfile();

        UserProfile result = service.updateCommanderFactions(profile.getId(), Set.of("syn-beta", "syn-alpha"), null,
                OWNER);

        assertThat(result.getCommanderFactions()).containsExactly("syn-alpha", "syn-beta");
        assertThat(result.getRoles()).isEqualTo(profile.getRoles());
        assertEvent(savedEvent(), DcisChange.UPDATED, profileIdOf("syn-owner"), null,
                HistoryEntries.commanderFactions(profile.getId(), Set.of("syn-alpha", "syn-beta"), Set.of()));
    }

    @Test
    void anAdminChangesAndRemovesCommanderFactions() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER).toBuilder()
                .commanderFactions(Set.of("syn-alpha", "syn-gone")).build());
        when(catalog.isKnownFaction("syn-alpha")).thenReturn(true);
        saveReturnsTheProfile();

        UserProfile result = service.updateCommanderFactions(profile.getId(), Set.of("syn-alpha"), null, ADMIN);

        assertThat(result.getCommanderFactions()).containsExactly("syn-alpha");
        assertEvent(savedEvent(), DcisChange.UPDATED, profileIdOf("syn-admin"), null,
                HistoryEntries.commanderFactions(profile.getId(), Set.of(), Set.of("syn-gone")));
    }

    @Test
    void anUnchangedChoiceWritesNothingAndNullMeansNone() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));

        assertThat(service.updateCommanderFactions(profile.getId(), null, null, OWNER)).isSameAs(profile);
        assertThat(service.updateCommanderFactions(profile.getId(), Set.of(), null, OWNER)).isSameAs(profile);
        verify(persistence, never()).save(any());
    }

    @Test
    void onlyTheOwnerAndAdminsChangeTheCommanderFactions() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));

        for (OperativeCaller denied : List.of(OperativeCaller.anonymous(), OTHER, ORGA, JUDGE)) {
            assertThatThrownBy(() -> service.updateCommanderFactions(profile.getId(), Set.of("syn-alpha"), null, denied))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verify(persistence, never()).save(any());
    }

    @Test
    void aProfileWithoutTheCommanderRoleHasNoCommanderFactions() {
        UserProfile profile = stored(profile("syn-owner", false));

        assertThatThrownBy(() -> service.updateCommanderFactions(profile.getId(), Set.of("syn-alpha"), null, OWNER))
                .isInstanceOf(InvalidUserProfileException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void anUnknownFactionIsRefused() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER));
        when(catalog.isKnownFaction("syn-missing")).thenReturn(false);

        assertThatThrownBy(() -> service.updateCommanderFactions(profile.getId(), Set.of("syn-missing"), null, OWNER))
                .isInstanceOf(UnknownFactionException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void theFormOfTheCommanderFactionsKeepsTheChangesOfOthers() {
        UserProfile profile = stored(profile("syn-owner", false, UserRole.COMMANDER).toBuilder()
                .commanderFactions(Set.of("syn-added")).build());
        when(catalog.isKnownFaction(any())).thenReturn(true);
        saveReturnsTheProfile();

        assertThat(service.updateCommanderFactions(profile.getId(), Set.of("syn-removed", "syn-new"),
                Set.of("syn-removed"), OWNER).getCommanderFactions()).containsExactly("syn-added", "syn-new");
    }

    @Test
    void aMissingProfileHasNoCommanderFactions() {
        UUID id = UUID.randomUUID();
        when(persistence.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateCommanderFactions(id, Set.of(), null, OWNER))
                .isInstanceOf(UserProfileNotFoundException.class);
    }
}
