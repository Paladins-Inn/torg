/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class OperativeCallerTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    private static final UUID OTHER_PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000b2");

    @Test
    void orgaAndAdminArePrivileged() {
        assertThat(new OperativeCaller("orga", Set.of("ORGA")).isPrivileged()).isTrue();
        assertThat(new OperativeCaller("admin", Set.of("PLAYER", "ADMIN")).isPrivileged()).isTrue();
        assertThat(new OperativeCaller("player", Set.of("PLAYER", "GM", "JUDGE")).isPrivileged()).isFalse();
    }

    @Test
    void missingRolesAreTreatedAsNoRoles() {
        OperativeCaller caller = new OperativeCaller("player", null);

        assertThat(caller.roles()).isEmpty();
        assertThat(caller.isPrivileged()).isFalse();
    }

    @Test
    void callerOwnsItsOwnProfile() {
        OperativeCaller caller = new OperativeCaller("tester42", Set.of("PLAYER"), PROFILE);

        assertThat(caller.owns(PROFILE)).isTrue();
        assertThat(caller.owns(OTHER_PROFILE)).isFalse();
        assertThat(caller.owns(null)).isFalse();
    }

    @Test
    void nobodyOwnsTheDataOfTheOrganisationAndACallerWithoutProfileOwnsNothing() {
        OperativeCaller withoutProfile = new OperativeCaller("tester42", Set.of("PLAYER"));

        assertThat(withoutProfile.profileId()).isNull();
        assertThat(withoutProfile.owns(null)).isFalse();
        assertThat(withoutProfile.owns(PROFILE)).isFalse();
        assertThat(withoutProfile.owns(OperativeCaller.NO_PROFILE)).isFalse();
    }

    @Test
    void theNameDecidesNoOwnership() {
        OperativeCaller namesake = new OperativeCaller(PROFILE.toString(), Set.of("PLAYER"), OTHER_PROFILE);

        assertThat(namesake.owns(PROFILE)).isFalse();
        assertThat(namesake.owns(OTHER_PROFILE)).isTrue();
    }

    @Test
    void theViewerIsTheProfileOrNoProfile() {
        assertThat(new OperativeCaller("tester42", Set.of("PLAYER"), PROFILE).viewer()).isEqualTo(PROFILE);
        assertThat(new OperativeCaller("tester42", Set.of("PLAYER")).viewer()).isEqualTo(OperativeCaller.NO_PROFILE);
        assertThat(new OperativeCaller("", Set.of(), PROFILE).viewer()).isEqualTo(OperativeCaller.NO_PROFILE);
        assertThat(OperativeCaller.anonymous().viewer()).isEqualTo(OperativeCaller.NO_PROFILE);
        assertThat(OperativeCaller.NO_PROFILE).isEqualTo(new UUID(0L, 0L));
    }

    @Test
    void theConstructorsSetIdentityAndProfile() {
        OperativeCaller full = new OperativeCaller("tester42", Set.of("PLAYER"), "https://issuer.example.org",
                "syn-subject", PROFILE);
        OperativeCaller withProfile = new OperativeCaller("tester42", Set.of("PLAYER"), PROFILE);
        OperativeCaller plain = new OperativeCaller("tester42", Set.of("PLAYER"));

        assertThat(full.issuer()).isEqualTo("https://issuer.example.org");
        assertThat(full.subject()).isEqualTo("syn-subject");
        assertThat(full.profileId()).isEqualTo(PROFILE);
        assertThat(withProfile.issuer()).isNull();
        assertThat(withProfile.subject()).isNull();
        assertThat(withProfile.profileId()).isEqualTo(PROFILE);
        assertThat(plain.issuer()).isNull();
        assertThat(plain.subject()).isNull();
        assertThat(plain.profileId()).isNull();
    }

    @Test
    void requiresAName() {
        assertThatNullPointerException().isThrownBy(() -> new OperativeCaller(null, Set.of()));
    }

    @Test
    void anonymousCallersOwnNothingAndHaveNoRights() {
        OperativeCaller anonymous = OperativeCaller.anonymous();

        assertThat(anonymous.isAnonymous()).isTrue();
        assertThat(anonymous.name()).isEmpty();
        assertThat(anonymous.roles()).isEmpty();
        assertThat(anonymous.profileId()).isNull();
        assertThat(anonymous.isPrivileged()).isFalse();
        assertThat(anonymous.owns(null)).isFalse();
        assertThat(new OperativeCaller("", Set.of(), PROFILE).owns(PROFILE)).isFalse();
        assertThat(new OperativeCaller("tester42", Set.of()).isAnonymous()).isFalse();
    }

    @Test
    void theLogsNameTheProfileIdButNeverTheUserName() {
        assertThat(new OperativeCaller("tester42", Set.of(), PROFILE).logId()).isEqualTo(PROFILE.toString());
        assertThat(new OperativeCaller("tester42", Set.of()).logId()).isEqualTo("anonymous");
        assertThat(OperativeCaller.anonymous().logId()).isEqualTo("anonymous");
        assertThat(new OperativeCaller("", Set.of(), PROFILE).logId()).isEqualTo("anonymous");
    }
}
