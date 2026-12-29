/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.TestListKey;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileListChoice;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import de.paladinsinn.torg.core.security.domain.event.UserProfileCreated;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.EnumSet;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * The use cases of the user profiles with the extensions of the role policy of the DCIS (ADR-053, ADR-056, ADR-064):
 * the public list, the history with its visibilities and manual entries, the self-service and the resignation, the
 * managers, the restore roles, the base role at the first web login, and the events of the role changes. All data is
 * synthetic.
 */
class UserProfileServiceRulesTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final UUID OWN_ID = UUID.fromString("0e000000-0000-4000-8000-000000000001");
    private static final UUID JUDGE_ID = UUID.fromString("0e000000-0000-4000-8000-000000000002");
    private static final UUID HANDLER_ID = UUID.fromString("0e000000-0000-4000-8000-000000000003");
    private static final UUID ORGA_ID = UUID.fromString("0e000000-0000-4000-8000-000000000004");
    private static final SecurityCaller OWNER = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of(Fixtures.HANDLER));
    private static final SecurityCaller JUDGE = new SecurityCaller(JUDGE_ID, ISSUER, "sub-judge",
            Set.of(Fixtures.JUDGE));
    private static final SecurityCaller HANDLER = new SecurityCaller(HANDLER_ID, ISSUER, "sub-handler",
            Set.of(Fixtures.HANDLER));
    private static final SecurityCaller ORGA = new SecurityCaller(ORGA_ID, ISSUER, "sub-orga", Set.of(Fixtures.ORGA));
    private static final SecurityCaller ANONYMOUS = SecurityCaller.anonymous();
    private static final PageRequest FIRST = new PageRequest(0, 10);

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort persistence = mock(UserProfilePersistencePort.class);
    private final ProfileHistoryPersistencePort history = mock(ProfileHistoryPersistencePort.class);
    private final IdentityProviderRolePort idp = mock(IdentityProviderRolePort.class);
    private final UserProfileEventPublisher events = mock(UserProfileEventPublisher.class);
    private UserProfileService service;

    @BeforeEach
    void setUp() {
        service = new UserProfileService(persistence, history, idp, new UserProfilePolicy(new ProfileExtensions(
                List.of())), new ProfileAccess(Fixtures.dcisPolicy(true)), List.of(), clock, UUID::randomUUID,
                events);
        when(persistence.save(any())).thenAnswer(call -> call.getArgument(0));
        when(history.append(any())).thenAnswer(call -> call.getArgument(0));
        when(idp.replaceRoles(anyString(), any())).thenReturn(Set.of());
        when(persistence.lockAndReadRoles(any(), any())).thenReturn(Fixtures.EVERY_ROLE);
    }

    private UserProfile own(final boolean visible, final String... roles) {
        UserProfile profile = UserProfile.newFor(OWN_ID, new UserProfile.Identity(ISSUER, "sub-own"), "syn-own",
                "Syn Own", null, Set.of(roles), null, clock).toBuilder().version(2L).publiclyVisible(visible).build();
        when(persistence.findById(OWN_ID)).thenReturn(Optional.of(profile));
        when(idp.roles("sub-own")).thenReturn(Set.of(roles));
        return profile;
    }

    private UserProfile closed() {
        UserProfile profile = own(false, Fixtures.JUDGE).close(java.time.Period.ofYears(3), clock);
        when(persistence.findById(OWN_ID)).thenReturn(Optional.of(profile));
        return profile;
    }

    private UserProfileRolesChanged publishedChange() {
        ArgumentCaptor<UserProfileEvent> event = ArgumentCaptor.forClass(UserProfileEvent.class);
        verify(events).publish(event.capture());
        return (UserProfileRolesChanged) event.getValue();
    }

    private ProfileHistoryEvent savedEvent() {
        ArgumentCaptor<UserProfileEvent> published = ArgumentCaptor.forClass(UserProfileEvent.class);
        verify(events, atLeastOnce()).publish(published.capture());
        RecordedHistory recorded = new RecordedHistory();
        published.getAllValues().forEach(recorded::publish);
        return recorded.only();
    }

    // ---- list ----

    @Test
    void everybodyListsThePublicProfilesAndTheOwnProfile() {
        Page<UserProfile> page = new Page<>(List.of(), 0, 10, 0);
        when(persistence.find(any(), any())).thenReturn(page);
        UserProfileFilter wanted = new UserProfileFilter(Fixtures.JUDGE, "syn", false, false);

        assertThat(service.list(wanted, FIRST, HANDLER)).isSameAs(page);
        verify(persistence).find(eq(wanted.publicFor(HANDLER_ID)), any());
        service.list(wanted, FIRST, ANONYMOUS);
        verify(persistence).find(eq(wanted.publicFor(null)), any());
        UserProfileFilter all = new UserProfileFilter(null, null, true, true);
        service.list(all, FIRST, JUDGE);
        verify(persistence).find(eq(all), any());
    }

    @Test
    void onlyAdminsAndManagersListLockedOrClosedProfiles() {
        assertThatThrownBy(() -> service.list(new UserProfileFilter(null, null, false, true), FIRST, HANDLER))
                .isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> service.list(new UserProfileFilter(null, null, true, false), FIRST, ANONYMOUS))
                .isInstanceOf(ProfileAccessDeniedException.class);
        verify(persistence, never()).find(any(), any());
    }

    // ---- history ----

    @Test
    void theRolesThatReadEveryEntryAndTheOwnerGetThePageAsStored() {
        own(true);
        Page<ProfileHistoryEvent> page = new Page<>(List.of(new ProfileHistoryEvent(UUID.randomUUID(), OWN_ID,
                HANDLER_ID, ProfileHistoryType.NOTE, "n", clock.instant(), HistoryVisibility.SECRET)), 0, 10, 1);
        when(history.findByProfile(eq(OWN_ID), any(), any(), any())).thenReturn(page);

        assertThat(service.history(OWN_ID, null, FIRST, ORGA)).isSameAs(page);
        verify(history).findByProfile(OWN_ID, EnumSet.allOf(HistoryVisibility.class), null, FIRST);
        assertThat(service.history(OWN_ID, null, FIRST, OWNER)).isSameAs(page);
        verify(history).findByProfile(OWN_ID, EnumSet.of(HistoryVisibility.PUBLIC, HistoryVisibility.PRIVATE), null,
                FIRST);
    }

    @Test
    void otherReadersGetThePublicAndTheirOwnPrivateEntriesWithoutForeignCreators() {
        own(true);
        ProfileHistoryEvent foreign = new ProfileHistoryEvent(UUID.randomUUID(), OWN_ID, JUDGE_ID,
                ProfileHistoryType.ROLES_CHANGED, "granted: judge", clock.instant());
        ProfileHistoryEvent mine = new ProfileHistoryEvent(UUID.randomUUID(), OWN_ID, HANDLER_ID,
                ProfileHistoryType.NOTE, "note", clock.instant(), HistoryVisibility.PRIVATE);
        when(history.findByProfile(eq(OWN_ID), any(), any(), any()))
                .thenReturn(new Page<>(List.of(foreign, mine), 0, 10, 2));

        Page<ProfileHistoryEvent> result = service.history(OWN_ID, null, FIRST, HANDLER);
        verify(history).findByProfile(OWN_ID, EnumSet.of(HistoryVisibility.PUBLIC), HANDLER_ID, FIRST);
        assertThat(result.content()).extracting(ProfileHistoryEvent::creatorProfileId)
                .containsExactly(null, HANDLER_ID);
        assertThat(result.totalElements()).isEqualTo(2);

        service.history(OWN_ID, null, FIRST, ANONYMOUS);
        verify(history).findByProfile(OWN_ID, EnumSet.of(HistoryVisibility.PUBLIC), null, FIRST);
    }

    @Test
    void theFilterOfTheVisibilityNarrowsTheEntries() {
        own(true);
        when(history.findByProfile(eq(OWN_ID), any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 10, 0));

        service.history(OWN_ID, HistoryVisibility.PRIVATE, FIRST, HANDLER);
        verify(history).findByProfile(OWN_ID, EnumSet.noneOf(HistoryVisibility.class), HANDLER_ID, FIRST);
        service.history(OWN_ID, HistoryVisibility.PUBLIC, FIRST, HANDLER);
        verify(history).findByProfile(OWN_ID, EnumSet.of(HistoryVisibility.PUBLIC), null, FIRST);
        assertThat(service.history(OWN_ID, HistoryVisibility.SECRET, FIRST, HANDLER).content()).isEmpty();
        assertThat(service.history(OWN_ID, HistoryVisibility.SECRET, FIRST, JUDGE).content()).isEmpty();
        verify(history).findByProfile(OWN_ID, EnumSet.of(HistoryVisibility.SECRET), null, FIRST);
    }

    @Test
    void aHiddenProfileHasNoReadableHistory() {
        own(false);
        assertThatThrownBy(() -> service.history(OWN_ID, null, FIRST, HANDLER))
                .isInstanceOf(ProfileNotFoundException.class);
        verifyNoInteractions(history);
    }

    @Test
    void theFormOfTheManualEntriesOffersTheAllowedVisibilities() {
        own(true);
        assertThat(service.manualHistoryVisibilities(OWN_ID, HANDLER))
                .containsExactlyInAnyOrder(HistoryVisibility.PUBLIC, HistoryVisibility.PRIVATE);
        assertThat(service.manualHistoryVisibilities(OWN_ID, ANONYMOUS)).isEmpty();
        assertThat(service.manualHistoryVisibilities(UUID.randomUUID(), HANDLER)).isEmpty();
        own(false);
        assertThat(service.manualHistoryVisibilities(OWN_ID, HANDLER)).isEmpty();
        assertThat(service.manualHistoryVisibilities(OWN_ID, JUDGE)).hasSize(3);
    }

    @Test
    void aManualEntryNamesItsCreatorAndKeepsItsVisibility() {
        own(true);
        ProfileHistoryEvent entry = service.addHistoryEntry(OWN_ID, HistoryVisibility.PRIVATE, "  a note  ", HANDLER);
        assertThat(entry.type()).isEqualTo(ProfileHistoryType.NOTE);
        assertThat(entry.visibility()).isEqualTo(HistoryVisibility.PRIVATE);
        assertThat(entry.creatorProfileId()).isEqualTo(HANDLER_ID);
        assertThat(entry.profileId()).isEqualTo(OWN_ID);
        assertThat(entry.data()).isEqualTo("a note");
        verify(history).append(entry);
    }

    @Test
    void aManualEntryNeedsAnAllowedVisibilityAndAText() {
        own(true);
        assertThatThrownBy(() -> service.addHistoryEntry(OWN_ID, HistoryVisibility.SECRET, "x", HANDLER))
                .isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> service.addHistoryEntry(OWN_ID, HistoryVisibility.PUBLIC, "x",
                new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-c", Set.of(Fixtures.COMMANDER))))
                .isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> service.addHistoryEntry(OWN_ID, null, null, HANDLER))
                .isInstanceOfSatisfying(InvalidProfileException.class, invalid -> assertThat(invalid.getViolations())
                        .extracting(Violation::field).containsExactly("visibility", "data"));
        assertThatThrownBy(() -> service.addHistoryEntry(OWN_ID, HistoryVisibility.PUBLIC, "  ", HANDLER))
                .isInstanceOf(InvalidProfileException.class);
        assertThatThrownBy(() -> service.addHistoryEntry(OWN_ID, HistoryVisibility.PUBLIC,
                "x".repeat(ProfileHistoryEvent.MAX_DATA_LENGTH + 1), HANDLER))
                .isInstanceOfSatisfying(InvalidProfileException.class, invalid -> assertThat(invalid.getViolations())
                        .extracting(Violation::code).containsExactly(Violation.LENGTH));
        own(false);
        assertThatThrownBy(() -> service.addHistoryEntry(OWN_ID, HistoryVisibility.PUBLIC, "x", HANDLER))
                .isInstanceOf(ProfileNotFoundException.class);
        verify(history, never()).append(any());
    }

    // ---- roles ----

    @Test
    void theOwnerSetsTheSelfServiceRolesAndTheChangeIsPublished() {
        own(false, Fixtures.HANDLER);
        UserProfile result = service.changeRoles(OWN_ID, Set.of(Fixtures.HANDLER, Fixtures.COMMANDER), 2L, OWNER);
        assertThat(result.getRoles()).containsExactlyInAnyOrder(Fixtures.HANDLER, Fixtures.COMMANDER);
        verify(idp).replaceRoles("sub-own", Set.of(Fixtures.HANDLER, Fixtures.COMMANDER));
        UserProfileRolesChanged change = publishedChange();
        assertThat(change.cause()).isEqualTo(RoleChangeCause.CHANGED);
        assertThat(change.granted()).containsExactly(Fixtures.COMMANDER);
        assertThat(change.actorProfileId()).isEqualTo(OWN_ID);
    }

    @Test
    void theOrgaNeverAppointsItselfAndNobodyAppointsOneself() {
        UserProfile profile = own(false, Fixtures.ORGA).toBuilder().build();
        SecurityCaller orgaOwner = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of(Fixtures.ORGA));
        assertThat(profile.getRoles()).containsExactly(Fixtures.ORGA);
        assertThatThrownBy(() -> service.changeRoles(OWN_ID, Set.of(Fixtures.ORGA, Fixtures.JUDGE), null, orgaOwner))
                .isInstanceOf(ProfileAccessDeniedException.class);
        assertThat(service.changeRoles(OWN_ID, Set.of(), null, orgaOwner).getRoles())
                .as("the resignation has its own use case, but the role form may revoke the role too").isEmpty();
        verify(events).publish(any());
    }

    @Test
    void theOwnerResignsAHeldResignableRole() {
        own(false, Fixtures.JUDGE, Fixtures.HANDLER);
        SecurityCaller judgeOwner = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of(Fixtures.JUDGE));
        UserProfile result = service.resignRole(OWN_ID, Fixtures.JUDGE, judgeOwner);
        assertThat(result.getRoles()).containsExactly(Fixtures.HANDLER);
        verify(idp).replaceRoles("sub-own", Set.of(Fixtures.HANDLER));
        ProfileHistoryEvent event = savedEvent();
        assertThat(event.type()).isEqualTo(ProfileHistoryType.ROLE_RESIGNED);
        assertThat(event.data()).isEqualTo("resigned: judge");
        UserProfileRolesChanged change = publishedChange();
        assertThat(change.cause()).isEqualTo(RoleChangeCause.RESIGNED);
        assertThat(change.lost(Fixtures.JUDGE)).isTrue();
    }

    @Test
    void theResignationIsCheckedAndOnlyForTheOwner() {
        own(false, Fixtures.HANDLER, Fixtures.ORGA);
        assertThat(codes(() -> service.resignRole(OWN_ID, " ", OWNER))).containsExactly(Violation.REQUIRED);
        assertThat(codes(() -> service.resignRole(OWN_ID, null, OWNER))).containsExactly(Violation.REQUIRED);
        assertThat(codes(() -> service.resignRole(OWN_ID, Fixtures.HANDLER, OWNER)))
                .containsExactly(Violation.RESIGN_ROLE);
        assertThat(codes(() -> service.resignRole(OWN_ID, Fixtures.JUDGE, OWNER)))
                .containsExactly(Violation.ROLE_NOT_HELD);
        assertThatThrownBy(() -> service.resignRole(OWN_ID, Fixtures.ORGA, JUDGE))
                .isInstanceOf(ProfileAccessDeniedException.class);
        verifyNoInteractions(events);
    }

    @Test
    void aProtectedOwnRoleIsNeverResigned() {
        UserProfileService protecting = new UserProfileService(persistence, history, idp,
                new UserProfilePolicy(new ProfileExtensions(List.of())), new ProfileAccess(new de.paladinsinn.torg
                .core.security.domain.RolePolicy(Fixtures.dcisCatalogue(), java.util.Map.of(), List.of(Fixtures.JUDGE),
                Fixtures.ADMIN, List.of(), de.paladinsinn.torg.core.security.domain.RolePolicy.Rules.builder()
                .resignable(Set.of(Fixtures.JUDGE)).build())), List.of(), clock, UUID::randomUUID, events);
        own(false, Fixtures.JUDGE);
        assertThat(codes(() -> protecting.resignRole(OWN_ID, Fixtures.JUDGE, OWNER)))
                .containsExactly(Violation.OWN_ROLE_PROTECTED);
    }

    @Test
    void aFailedStoreOfAResignationSetsTheIdentityProviderBackAndPublishesNothing() {
        own(false, Fixtures.JUDGE);
        when(idp.replaceRoles(eq("sub-own"), eq(Set.of()))).thenReturn(Set.of(Fixtures.JUDGE));
        when(persistence.save(any())).thenThrow(new IllegalStateException("db"));
        assertThatThrownBy(() -> service.resignRole(OWN_ID, Fixtures.JUDGE, OWNER))
                .isInstanceOf(IllegalStateException.class);
        verify(idp).replaceRoles("sub-own", Set.of(Fixtures.JUDGE));
        verifyNoInteractions(events);
    }

    @Test
    void managersReloadTheRolesAndTheChangeIsPublished() {
        own(false, Fixtures.JUDGE);
        when(idp.roles("sub-own")).thenReturn(Set.of(Fixtures.HANDLER));
        UserProfile result = service.reloadRoles(OWN_ID, JUDGE);
        assertThat(result.getRoles()).containsExactly(Fixtures.HANDLER);
        UserProfileRolesChanged change = publishedChange();
        assertThat(change.cause()).isEqualTo(RoleChangeCause.RELOADED);
        assertThat(change.lost(Fixtures.JUDGE)).isTrue();
        assertThatThrownBy(() -> service.reloadRoles(OWN_ID, HANDLER)).isInstanceOf(ProfileAccessDeniedException.class);
    }

    // ---- restore ----

    @Test
    void managersAndTheOwnerRestoreAClosedProfile() {
        closed();
        assertThat(service.restore(OWN_ID, JUDGE).isClosed()).isFalse();
        assertThat(service.restore(OWN_ID, OWNER).isClosed()).isFalse();
        assertThatThrownBy(() -> service.restore(OWN_ID, HANDLER)).isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(OWN_ID, ANONYMOUS)).isInstanceOf(ProfileAccessDeniedException.class);
        verify(persistence, never()).findById(isNull());
    }

    // ---- login ----

    @Test
    void theFirstWebLoginAddsTheBaseRoleAndAsksTheIdentityProvider() {
        when(persistence.findByIdentity(any(), any())).thenReturn(Optional.empty());
        when(persistence.findByUserName(any())).thenReturn(Optional.empty());
        SignedIn signedIn = service.signIn(login(Set.of(Fixtures.COMMANDER)));
        assertThat(signedIn.roles()).containsExactlyInAnyOrder(Fixtures.HANDLER, Fixtures.COMMANDER);
        verify(idp).grant("sub-new", Fixtures.HANDLER);
        assertThat(savedEvent().data()).contains(Fixtures.HANDLER);
        verify(events).publish(any(UserProfileCreated.class));
        verifyNoMoreInteractions(events);
    }

    @Test
    void aFailedGrantOfTheBaseRoleKeepsTheLogin() {
        when(persistence.findByIdentity(any(), any())).thenReturn(Optional.empty());
        when(persistence.findByUserName(any())).thenReturn(Optional.empty());
        doThrow(new IdentityProviderUnavailableException("down", null)).when(idp).grant(any(), any());
        assertThat(service.signIn(login(Set.of())).roles()).containsExactly(Fixtures.HANDLER);
    }

    @Test
    void theBaseRoleIsNotAskedForTwiceNorByABearerToken() {
        when(persistence.findByIdentity(any(), any())).thenReturn(Optional.empty());
        when(persistence.findByUserName(any())).thenReturn(Optional.empty());
        assertThat(service.signIn(login(Set.of(Fixtures.HANDLER))).roles()).containsExactly(Fixtures.HANDLER);
        assertThat(service.signInWithBearerToken(login(Set.of())).roles()).isEmpty();
        verify(idp, never()).grant(any(), any());
    }

    @Test
    void aSynchronisationAtTheLoginPublishesTheChange() {
        UserProfile profile = UserProfile.newFor(OWN_ID, new UserProfile.Identity(ISSUER, "sub-new"), "syn-new",
                "Syn New", null, Set.of(Fixtures.JUDGE), null, clock).toBuilder().version(1L).build();
        when(persistence.findByIdentity(ISSUER, "sub-new")).thenReturn(Optional.of(profile));
        when(persistence.findByUserName(any())).thenReturn(Optional.of(profile));
        service.signIn(login(Set.of(Fixtures.HANDLER)));
        UserProfileRolesChanged change = publishedChange();
        assertThat(change.cause()).isEqualTo(RoleChangeCause.SYNCHRONIZED);
        assertThat(change.lost(Fixtures.JUDGE)).isTrue();
        assertThat(change.actorProfileId()).isEqualTo(OWN_ID);
    }

    @Test
    void aRenameAtTheLoginPublishesNoRoleChange() {
        UserProfile profile = UserProfile.newFor(OWN_ID, new UserProfile.Identity(ISSUER, "sub-new"), "old-name",
                "Syn New", null, Set.of(Fixtures.HANDLER), null, clock).toBuilder().version(1L).build();
        when(persistence.findByIdentity(ISSUER, "sub-new")).thenReturn(Optional.of(profile));
        when(persistence.findByUserName(any())).thenReturn(Optional.empty());
        service.signIn(login(Set.of(Fixtures.HANDLER)));
        verify(events).publish(new UserProfileChanged(OWN_ID, ProfileHistoryType.USER_NAME_CHANGED, OWN_ID,
                clock.instant()));
        verifyNoMoreInteractions(events);
    }

    private static LoginIdentity login(final Set<String> roles) {
        return new LoginIdentity(ISSUER, "sub-new", "syn-new", "Syn New", null, roles, null);
    }

    private static List<String> codes(final Runnable call) {
        try {
            call.run();
        } catch (InvalidProfileException invalid) {
            return invalid.getViolations().stream().map(Violation::code).toList();
        }
        throw new AssertionError("No violation.");
    }

    /** The additional key of the application (ADR-064): the choice of a request, and the filter of each viewer keeps it. */
    @Test
    void theChoiceForTheKeyOfTheApplicationComesFromTheRequest() {
        TestListKey key = new TestListKey();
        UserProfileService extended = new UserProfileService(persistence, history, idp, new UserProfilePolicy(
                new ProfileExtensions(List.of())), new ProfileAccess(Fixtures.dcisPolicy(true)), List.of(key), clock,
                UUID::randomUUID, events);

        assertThat(service.listChoice(name -> "x", OWNER)).isSameAs(ProfileListChoice.NONE);
        assertThat(extended.listChoice(name -> null, OWNER)).isEqualTo(new ProfileListChoice(key, null, false, List.of()));
        assertThat(extended.listChoice(Map.of("team", " ", "sort", "name")::get, OWNER).value()).isNull();
        assertThat(extended.listChoice(Map.of("team", " a ", "sort", "team")::get, ANONYMOUS))
                .isEqualTo(new ProfileListChoice(key, "a", true, List.of("z", "a")));
        assertThat(key.everyProfile).as("a visitor sees the public profiles only").isFalse();
        extended.listChoice(Map.of("sort", "team")::get, JUDGE);
        assertThat(key.everyProfile).isTrue();

        ProfileListChoice choice = extended.listChoice(Map.of("team", "a")::get, OWNER);
        when(persistence.find(any(), any())).thenReturn(new Page<>(List.of(), 0, 10, 0));
        extended.list(new UserProfileFilter(null, null, false, false, choice), FIRST, OWNER);
        verify(persistence).find(new UserProfileFilter(null, null, false, false, true, OWN_ID, choice), FIRST);
    }
}
