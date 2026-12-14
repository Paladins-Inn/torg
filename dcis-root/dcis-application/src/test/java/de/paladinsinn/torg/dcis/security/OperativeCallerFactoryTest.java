/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeCallerFactoryTest {
    private final OperativeCallerFactory factory = new OperativeCallerFactory();

    @Test
    void takesNameAndRolesWithoutPrefix() {
        GrantedAuthority withoutName = () -> null;
        TestingAuthenticationToken authentication = new TestingAuthenticationToken("klenkes74", "n/a", List.of(
                new SimpleGrantedAuthority("ROLE_PLAYER"),
                new SimpleGrantedAuthority("ROLE_ORGA"),
                new SimpleGrantedAuthority("SCOPE_openid"),
                withoutName));

        OperativeCaller caller = factory.from(authentication);

        assertThat(caller.name()).isEqualTo("klenkes74");
        assertThat(caller.roles()).containsExactlyInAnyOrder("PLAYER", "ORGA");
        assertThat(caller.isPrivileged()).isTrue();
    }

    @Test
    void missingAnonymousOrUnauthenticatedMeansAnonymousCaller() {
        TestingAuthenticationToken unauthenticated = new TestingAuthenticationToken("klenkes74", "n/a", "ROLE_ORGA");
        unauthenticated.setAuthenticated(false);

        assertThat(factory.from(null).isAnonymous()).isTrue();
        assertThat(factory.from(new AnonymousAuthenticationToken("key", "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")))).isAnonymous()).isTrue();
        assertThat(factory.from(unauthenticated).isAnonymous()).isTrue();
        assertThat(factory.from(unauthenticated).isPrivileged()).isFalse();
    }
}
