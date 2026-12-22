/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Who grants and removes which role (ADR-056): admins every role, orgas the role {@code JUDGE} of other profiles, the
 * owner the self-service roles and the resignation, and nobody else anything. All names are synthetic.
 */
class UserProfileRolePolicyTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-22T10:00:00Z"), ZoneOffset.UTC);
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    private static OperativeCaller caller(final String subject, final String... roles) {
        return new OperativeCaller("syn-" + subject, Set.of(roles), ISSUER, subject, UUID.randomUUID());
    }

    private static UserProfile profileOf(final String subject, final UserRole... roles) {
        return UserProfile.newFor(ISSUER, subject, "syn-" + subject, "Name", null, Set.of(roles), CLOCK);
    }

    @Test
    void anAdminGrantsAndRemovesEveryRoleOfEveryProfile() {
        OperativeCaller admin = caller("admin", "ADMIN");
        UserProfile other = profileOf("other");
        UserProfile own = profileOf("admin", UserRole.ADMIN);

        for (UserRole role : UserRole.values()) {
            assertThat(UserProfileRolePolicy.mayGrant(admin, other, role)).isTrue();
            assertThat(UserProfileRolePolicy.mayRemove(admin, other, role)).isTrue();
            assertThat(UserProfileRolePolicy.mayRemove(admin, own, role)).isTrue();
        }
        assertThat(UserProfileRolePolicy.settableRoles(admin, other)).containsExactly(UserRole.values());
        assertThat(UserProfileRolePolicy.settableRoles(admin, own)).containsExactly(UserRole.values());
    }

    @Test
    void anOrgaAppointsAndRemovesOnlyJudgesOfOtherProfiles() {
        OperativeCaller orga = caller("orga", "HANDLER", "ORGA");
        UserProfile other = profileOf("other");

        for (UserRole role : UserRole.values()) {
            assertThat(UserProfileRolePolicy.mayGrant(orga, other, role)).isEqualTo(role == UserRole.JUDGE);
            assertThat(UserProfileRolePolicy.mayRemove(orga, other, role)).isEqualTo(role == UserRole.JUDGE);
        }
        assertThat(UserProfileRolePolicy.settableRoles(orga, other)).containsExactly(UserRole.JUDGE);
    }

    @Test
    void anOrgaDoesNotAppointItselfAsJudge() {
        OperativeCaller orga = caller("orga", "HANDLER", "ORGA");
        UserProfile own = profileOf("orga", UserRole.ORGA);

        assertThat(UserProfileRolePolicy.mayGrant(orga, own, UserRole.JUDGE)).isFalse();
        assertThat(UserProfileRolePolicy.mayRemove(orga, own, UserRole.ORGA)).isTrue();
        assertThat(UserProfileRolePolicy.settableRoles(orga, own))
                .containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER);
    }

    @Test
    void theOwnerSetsTheSelfServiceRolesAndRemovesTheResignableOnes() {
        OperativeCaller owner = caller("owner", "HANDLER");
        UserProfile own = profileOf("owner", UserRole.JUDGE);

        assertThat(UserProfileRolePolicy.mayGrant(owner, own, UserRole.HANDLER)).isTrue();
        assertThat(UserProfileRolePolicy.mayGrant(owner, own, UserRole.COMMANDER)).isTrue();
        assertThat(UserProfileRolePolicy.mayGrant(owner, own, UserRole.JUDGE)).isFalse();
        assertThat(UserProfileRolePolicy.mayGrant(owner, own, UserRole.ORGA)).isFalse();
        assertThat(UserProfileRolePolicy.mayGrant(owner, own, UserRole.ADMIN)).isFalse();
        assertThat(UserProfileRolePolicy.mayRemove(owner, own, UserRole.COMMANDER)).isTrue();
        assertThat(UserProfileRolePolicy.mayRemove(owner, own, UserRole.JUDGE)).isTrue();
        assertThat(UserProfileRolePolicy.mayRemove(owner, own, UserRole.ORGA)).isTrue();
        assertThat(UserProfileRolePolicy.mayRemove(owner, own, UserRole.ADMIN)).isFalse();
        assertThat(UserProfileRolePolicy.settableRoles(owner, own))
                .isEqualTo(EnumSet.of(UserRole.HANDLER, UserRole.COMMANDER));
    }

    @Test
    void aJudgeAndAHandlerSetNoRoleOfOtherProfiles() {
        UserProfile other = profileOf("other", UserRole.JUDGE);

        for (OperativeCaller caller : new OperativeCaller[]{caller("judge", "HANDLER", "JUDGE"),
                caller("commander", "HANDLER", "COMMANDER"), OperativeCaller.anonymous()}) {
            for (UserRole role : UserRole.values()) {
                assertThat(UserProfileRolePolicy.mayGrant(caller, other, role)).isFalse();
                assertThat(UserProfileRolePolicy.mayRemove(caller, other, role)).isFalse();
            }
            assertThat(UserProfileRolePolicy.settableRoles(caller, other)).isEmpty();
            assertThat(UserProfileRolePolicy.resignableRoles(caller, other)).isEmpty();
        }
    }

    @Test
    void theOwnerResignsTheHeldRolesJudgeAndOrga() {
        OperativeCaller owner = caller("owner", "HANDLER", "JUDGE", "ORGA");

        assertThat(UserProfileRolePolicy.resignableRoles(owner, profileOf("owner", UserRole.JUDGE, UserRole.ORGA,
                UserRole.COMMANDER))).containsExactlyInAnyOrder(UserRole.JUDGE, UserRole.ORGA);
        assertThat(UserProfileRolePolicy.resignableRoles(owner, profileOf("owner", UserRole.ORGA)))
                .containsExactly(UserRole.ORGA);
        assertThat(UserProfileRolePolicy.resignableRoles(owner, profileOf("owner"))).isEmpty();
    }
}
