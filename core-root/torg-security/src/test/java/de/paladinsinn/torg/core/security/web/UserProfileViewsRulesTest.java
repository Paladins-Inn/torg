/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FragmentContext;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Tab;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static de.paladinsinn.torg.core.security.web.WebFixtures.ISSUER;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The view models of the detail page with the extensions of the role policy and the switches (ADR-056, ADR-064): the
 * connections tab with one of the two connections, the resignation without other role controls, a protected own role
 * that is not offered for resignation, and the restore of the own closed profile of an admin.
 */
class UserProfileViewsRulesTest {
    private static final SecurityCaller OWNER = new SecurityCaller(OWNER_ID, ISSUER, "owner", Set.of(Fixtures.JUDGE));

    private static UserProfileViews views(final RolePolicy policy, final boolean discord, final boolean driveThru) {
        return new UserProfileViews(new ProfileAccess(policy), WebFixtures.lifetime(),
                new UserProfileWebSettings("/user-profile", "v", "/login", "X-API-Key", "/link", 20, discord,
                        driveThru), WebFixtures.time(), List.of(), WebFixtures.CLOCK, null);
    }

    private static DetailView detail(final UserProfileViews views, final UserProfile profile,
                                     final SecurityCaller caller) {
        return views.detail(new MockHttpServletRequest(), profile, caller, EN, null, List.of(), null, Map.of());
    }

    private static RolePolicy resignOnly(final List<String> protectedOwn) {
        return new RolePolicy(Fixtures.dcisCatalogue(), Map.of(), protectedOwn, Fixtures.ADMIN, List.of(),
                RolePolicy.Rules.builder().resignable(Set.of(Fixtures.JUDGE)).build());
    }

    @Test
    void theConnectionsTabShowsWithOneOfTheTwoConnections() {
        DetailView onlyKey = detail(views(Fixtures.dcisPolicy(false), false, true), WebFixtures.owner(), OWNER);
        assertThat(onlyKey.discord()).isNull();
        assertThat(onlyKey.driveThru()).isNotNull();
        assertThat(onlyKey.tabs()).extracting(Tab::id).contains("connections");
        DetailView onlyDiscord = detail(views(Fixtures.dcisPolicy(false), true, false), WebFixtures.owner(), OWNER);
        assertThat(onlyDiscord.discord()).isNotNull();
        assertThat(onlyDiscord.driveThru()).isNull();
        assertThat(onlyDiscord.tabs()).extracting(Tab::id).contains("connections");
    }

    @Test
    void theResignationAloneMakesARoleFormAndAProtectedRoleIsNotOffered() {
        DetailView resigns = detail(views(resignOnly(List.of()), true, true), WebFixtures.owner(Fixtures.JUDGE), OWNER);
        assertThat(resigns.roleForm()).isNotNull();
        assertThat(resigns.roleForm().changesRoles()).isFalse();
        assertThat(resigns.roleForm().reloadAction()).isNull();
        assertThat(resigns.roleForm().resign()).extracting(UserProfileViewModels.RoleChoice::value)
                .containsExactly(Fixtures.JUDGE);

        DetailView protectedOwn = detail(views(resignOnly(List.of(Fixtures.JUDGE)), true, true),
                WebFixtures.owner(Fixtures.JUDGE), OWNER);
        assertThat(protectedOwn.roleForm()).isNull();
    }

    @Test
    void anAdminRestoresTheOwnClosedProfileOnlyIfOwnersRestore() {
        SecurityCaller ownAdmin = new SecurityCaller(OWNER_ID, ISSUER, "owner", Set.of(Fixtures.ADMIN));
        UserProfile closed = WebFixtures.owner(Fixtures.ADMIN).close(Period.ofYears(3), WebFixtures.CLOCK);
        assertThat(detail(views(Fixtures.policy(), true, true), closed, ownAdmin).admin()).isNull();
        assertThat(detail(views(Fixtures.dcisPolicy(false), true, true), closed, ownAdmin).admin().restoreAction())
                .isEqualTo("/user-profile/" + OWNER_ID + "/restore");
    }

    @Test
    void theOldContextManagesForTheOwnerOrTheAdmin() {
        assertThat(new FragmentContext("id", false, true, true, "/p", null, EN).manages()).isTrue();
        assertThat(new FragmentContext("id", false, false, true, "/p", null, EN).manages()).isFalse();
    }
}
