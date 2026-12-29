/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * The access rules of the extensions of the role policy (ADR-053, ADR-056, ADR-064): managers, contact data, public
 * profiles, key viewers, restore roles, and the visibility of the history entries; the Torg Codex keeps its rules.
 */
class ProfileAccessRulesTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final UUID OWN_ID = UUID.fromString("0d000000-0000-4000-8000-000000000001");
    private static final UUID JUDGE_ID = UUID.fromString("0d000000-0000-4000-8000-000000000002");
    private static final UUID HANDLER_ID = UUID.fromString("0d000000-0000-4000-8000-000000000003");
    private static final SecurityCaller OWNER = new SecurityCaller(OWN_ID, ISSUER, "sub-own",
            Set.of(Fixtures.HANDLER));
    private static final SecurityCaller JUDGE = new SecurityCaller(JUDGE_ID, ISSUER, "sub-judge",
            Set.of(Fixtures.JUDGE));
    private static final SecurityCaller HANDLER = new SecurityCaller(HANDLER_ID, ISSUER, "sub-handler",
            Set.of(Fixtures.HANDLER));
    private static final SecurityCaller ADMIN = new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-admin",
            Set.of(Fixtures.ADMIN));
    private static final SecurityCaller ANONYMOUS = SecurityCaller.anonymous();
    private static final SecurityCaller NO_PROFILE = new SecurityCaller(null, ISSUER, "sub-none",
            Set.of(Fixtures.HANDLER));

    private final ProfileAccess dcis = new ProfileAccess(Fixtures.dcisPolicy(true));
    private final ProfileAccess codex = new ProfileAccess(Fixtures.policy());

    private static UserProfile profile(final boolean visible, final boolean closed) {
        UserProfile result = UserProfile.builder().id(OWN_ID).version(1L).created(NOW).modified(NOW).issuer(ISSUER)
                .subject("sub-own").userName("syn-own").name("Syn Own").publiclyVisible(visible).build();
        return closed ? result.toBuilder().closedAt(NOW).purgeAfter(NOW).build() : result;
    }

    private static ProfileHistoryEvent entry(final HistoryVisibility visibility, final UUID creator) {
        return new ProfileHistoryEvent(UUID.randomUUID(), OWN_ID, creator, ProfileHistoryType.NOTE, "n", NOW,
                visibility);
    }

    @Test
    void everybodyClosesTheOwnAccountExceptAnAdminAndManagersCloseTheAccountsOfOthers() {
        UserProfile own = profile(true, false);
        UserProfile admins = own.toBuilder().subject("sub-admin").build();

        assertThat(dcis.closes(OWNER, own)).isTrue();
        assertThat(dcis.closes(JUDGE, own)).isTrue();
        assertThat(dcis.closes(ADMIN, own)).isTrue();
        assertThat(dcis.closes(ADMIN, admins)).as("the last admin never locks the system out").isFalse();
        assertThat(dcis.closes(HANDLER, own)).isFalse();
        assertThat(dcis.closes(ANONYMOUS, own)).isFalse();
        assertThat(codex.closes(JUDGE, own)).isFalse();
    }

    @Test
    void managersManageEveryProfileButSeeNoContactData() {
        UserProfile closed = profile(false, true);
        assertThat(dcis.isManager(JUDGE)).isTrue();
        assertThat(dcis.isManager(ANONYMOUS)).isFalse();
        assertThat(dcis.manages(JUDGE, closed)).isTrue();
        assertThat(dcis.sees(JUDGE, closed)).isTrue();
        assertThat(dcis.seesContactData(JUDGE, closed)).isFalse();
        assertThat(dcis.seesContactData(OWNER, closed)).isTrue();
        assertThat(dcis.seesContactData(ADMIN, closed)).isTrue();
        assertThat(dcis.listsProfiles(JUDGE)).isTrue();
        assertThat(dcis.listsAll(JUDGE)).isTrue();
        assertThat(dcis.listsAll(ADMIN)).isTrue();
        assertThat(dcis.listsAll(HANDLER)).isFalse();
        assertThat(dcis.reloadsRoles(JUDGE)).isTrue();
        assertThat(dcis.reloadsRoles(HANDLER)).isFalse();
        assertThat(dcis.reloadsRoles(ADMIN)).isTrue();
    }

    @Test
    void publicProfilesAreVisibleToEveryoneWhileActive() {
        assertThat(dcis.publicProfiles()).isTrue();
        assertThat(dcis.sees(ANONYMOUS, profile(true, false))).isTrue();
        assertThat(dcis.sees(HANDLER, profile(true, false))).isTrue();
        assertThat(dcis.sees(HANDLER, profile(false, false))).isFalse();
        assertThat(dcis.sees(ANONYMOUS, profile(true, true))).isFalse();
        assertThat(dcis.listsProfiles(ANONYMOUS)).isFalse();
        assertThat(codex.publicProfiles()).isFalse();
        assertThat(codex.sees(ANONYMOUS, profile(true, false))).as("the Torg Codex keeps its rule").isFalse();
        assertThat(new ProfileAccess(Fixtures.dcisPolicy(false)).sees(HANDLER, profile(true, false))).isFalse();
    }

    @Test
    void keyViewersAndRestoreRolesActOnEveryProfile() {
        UserProfile closed = profile(false, true);
        assertThat(dcis.managesKeys(JUDGE, OWN_ID)).isTrue();
        assertThat(dcis.managesKeys(HANDLER, OWN_ID)).isFalse();
        assertThat(dcis.managesKeys(new SecurityCaller(null, null, null, Set.of(Fixtures.JUDGE)), OWN_ID)).isFalse();
        assertThat(dcis.restores(JUDGE, closed)).isTrue();
        assertThat(dcis.restores(OWNER, closed)).as("owners restore in the DCIS").isTrue();
        assertThat(dcis.restores(HANDLER, closed)).isFalse();
        assertThat(dcis.restores(new SecurityCaller(null, null, null, Set.of(Fixtures.JUDGE)), closed)).isFalse();
        assertThat(dcis.restoresAny(HANDLER)).isTrue();
        assertThat(dcis.restoresAny(ANONYMOUS)).isFalse();
        assertThat(codex.restores(new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of()), closed)).isFalse();
        assertThat(codex.restoresAny(new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of()))).isFalse();
        assertThat(codex.restoresAny(new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of(Fixtures.ADMIN))))
                .isTrue();
        assertThat(new ProfileAccess(Fixtures.dcisPolicy(false))
                .restoresAny(new SecurityCaller(OWN_ID, ISSUER, "s", Set.of(Fixtures.JUDGE)))).isTrue();
    }

    @Test
    void theHistoryFollowsTheVisibilityOfItsEntries() {
        UserProfile visible = profile(true, false);
        assertThat(dcis.readsHistory(ANONYMOUS, visible)).isTrue();
        assertThat(dcis.readsHistory(HANDLER, profile(false, false))).isFalse();
        assertThat(codex.readsHistory(ANONYMOUS, visible)).isFalse();
        assertThat(codex.readsHistory(OWNER, visible)).isTrue();

        assertThat(dcis.visibleHistory(JUDGE, visible)).containsExactlyInAnyOrder(HistoryVisibility.values());
        assertThat(dcis.visibleHistory(OWNER, visible))
                .containsExactlyInAnyOrder(HistoryVisibility.PUBLIC, HistoryVisibility.PRIVATE);
        assertThat(dcis.visibleHistory(HANDLER, visible)).containsExactly(HistoryVisibility.PUBLIC);
        assertThat(dcis.readsAllHistory(ANONYMOUS)).isFalse();

        assertThat(dcis.seesEntry(HANDLER, visible, entry(HistoryVisibility.PRIVATE, HANDLER_ID))).isTrue();
        assertThat(dcis.seesEntry(HANDLER, visible, entry(HistoryVisibility.PRIVATE, JUDGE_ID))).isFalse();
        assertThat(dcis.seesEntry(HANDLER, visible, entry(HistoryVisibility.SECRET, HANDLER_ID))).isFalse();
        assertThat(dcis.seesEntry(HANDLER, visible, entry(HistoryVisibility.PUBLIC, null))).isTrue();

        assertThat(dcis.seesCreator(JUDGE, visible, entry(HistoryVisibility.PUBLIC, HANDLER_ID))).isTrue();
        assertThat(dcis.seesCreator(OWNER, visible, entry(HistoryVisibility.PUBLIC, HANDLER_ID))).isTrue();
        assertThat(dcis.seesCreator(HANDLER, visible, entry(HistoryVisibility.PUBLIC, HANDLER_ID))).isTrue();
        assertThat(dcis.seesCreator(HANDLER, visible, entry(HistoryVisibility.PUBLIC, JUDGE_ID))).isFalse();
    }

    @Test
    void theManualEntriesNeedASignedInCallerWithProfile() {
        assertThat(dcis.manualHistoryVisibilities(HANDLER))
                .containsExactlyInAnyOrder(HistoryVisibility.PUBLIC, HistoryVisibility.PRIVATE);
        assertThat(dcis.manualHistoryVisibilities(ANONYMOUS)).isEmpty();
        assertThat(dcis.manualHistoryVisibilities(NO_PROFILE)).isEmpty();
        assertThat(codex.manualHistoryVisibilities(ADMIN)).isEmpty();
    }

    @Test
    void theFilterOfThePublicProfilesKeepsTheOwnProfile() {
        UserProfileFilter filter = new UserProfileFilter("judge", " x ", true, true);
        assertThat(filter.publicOnly()).isFalse();
        assertThat(filter.ownProfileId()).isNull();
        UserProfileFilter publicOnes = filter.publicFor(OWN_ID);
        assertThat(publicOnes).isEqualTo(new UserProfileFilter("judge", "x", false, false, true, OWN_ID, null));
        assertThat(new UserProfileFilter(null, null, false, false, false, OWN_ID, null).ownProfileId())
                .as("only the public filter keeps the own profile").isNull();
    }

    @Test
    void theIdentityProviderGrantsOneRoleWithTheWritePathOfAllRoles() {
        IdentityProviderRolePort port = mock(IdentityProviderRolePort.class, withSettings()
                .defaultAnswer(CALLS_REAL_METHODS));
        when(port.roles("sub")).thenReturn(Set.of(Fixtures.COMMANDER));
        when(port.replaceRoles(any(), any())).thenReturn(Set.of());
        port.grant("sub", Fixtures.HANDLER);
        verify(port).replaceRoles("sub", Set.of(Fixtures.COMMANDER, Fixtures.HANDLER));

        IdentityProviderRolePort holder = mock(IdentityProviderRolePort.class, withSettings()
                .defaultAnswer(CALLS_REAL_METHODS));
        when(holder.roles("sub")).thenReturn(Set.of(Fixtures.HANDLER));
        holder.grant("sub", Fixtures.HANDLER);
        verify(holder, never()).replaceRoles(any(), any());
    }

    @Test
    void theOldReadOfTheHistoryReadsEveryVisibility() {
        ProfileHistoryPersistencePort port = mock(ProfileHistoryPersistencePort.class, withSettings()
                .defaultAnswer(CALLS_REAL_METHODS));
        Page<ProfileHistoryEvent> page = new Page<>(java.util.List.of(), 0, 5, 0);
        when(port.findByProfile(any(), any(), any(), any())).thenReturn(page);
        PageRequest request = new PageRequest(0, 5);
        assertThat(port.findByProfile(OWN_ID, request)).isSameAs(page);
        verify(port).findByProfile(OWN_ID, EnumSet.allOf(HistoryVisibility.class), null, request);
    }

    @Test
    void theDefaultsOfThePortsDoNothing() {
        UserProfileEventPublisher.NONE.publish(new UserProfileRolesChanged(OWN_ID, Set.of(), Set.of(),
                RoleChangeCause.CHANGED, null, NOW));
        UserProfileQuery query = mock(UserProfileQuery.class, withSettings().defaultAnswer(CALLS_REAL_METHODS));
        Page<ProfileHistoryEvent> page = new Page<>(java.util.List.of(), 0, 5, 0);
        when(query.history(any(), (HistoryVisibility) any(), any(), any())).thenReturn(page);
        assertThat(query.history(OWN_ID, new PageRequest(0, 5), OWNER)).isSameAs(page);
        assertThat(new ProfileExtension.ProfilePageFragment("t", "x", "k").publicTab()).isFalse();
        assertThat(Optional.of(new ProfileExtension.ProfilePageFragment("t", "x", "k", true))
                .map(ProfileExtension.ProfilePageFragment::publicTab)).contains(true);
    }
}
