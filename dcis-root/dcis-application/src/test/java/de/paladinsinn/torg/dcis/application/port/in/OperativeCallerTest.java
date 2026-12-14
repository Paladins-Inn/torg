/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class OperativeCallerTest {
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
    void callerOwnsItsOwnNamespace() {
        OperativeCaller caller = new OperativeCaller("klenkes74", Set.of("PLAYER"));

        assertThat(caller.owns("klenkes74")).isTrue();
        assertThat(caller.owns("someone-else")).isFalse();
        assertThat(caller.owns(null)).isFalse();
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
        assertThat(anonymous.isPrivileged()).isFalse();
        assertThat(anonymous.owns("")).isFalse();
        assertThat(new OperativeCaller("klenkes74", Set.of()).isAnonymous()).isFalse();
    }
}
