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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class OperativeCallerFactoryTest {
    /** Reads the profile of the authority type of this test, as the DCIS wiring reads the one of torg-security. */
    private final OperativeCallerFactory factory = new OperativeCallerFactory(authorities -> authorities.stream()
            .filter(ProfileAuthority.class::isInstance).map(ProfileAuthority.class::cast)
            .map(ProfileAuthority::profileId).findFirst());

    /** The profile authority of the test: recognized by its type. */
    private record ProfileAuthority(UUID profileId) implements GrantedAuthority {
        @Override
        public String getAuthority() {
            return "TORG_USER_PROFILE";
        }
    }

    @Test
    void takesNameAndRolesWithoutPrefix() {
        GrantedAuthority withoutName = () -> null;
        TestingAuthenticationToken authentication = new TestingAuthenticationToken("tester42", "n/a", List.of(
                new SimpleGrantedAuthority("ROLE_PLAYER"),
                new SimpleGrantedAuthority("ROLE_ORGA"),
                new SimpleGrantedAuthority("SCOPE_openid"),
                withoutName));

        OperativeCaller caller = factory.from(authentication);

        assertThat(caller.name()).isEqualTo("tester42");
        assertThat(caller.roles()).containsExactlyInAnyOrder("PLAYER", "ORGA");
        assertThat(caller.isPrivileged()).isTrue();
    }

    @Test
    void missingAnonymousOrUnauthenticatedMeansAnonymousCaller() {
        TestingAuthenticationToken unauthenticated = new TestingAuthenticationToken("tester42", "n/a", "ROLE_ORGA");
        unauthenticated.setAuthenticated(false);

        assertThat(factory.from(null).isAnonymous()).isTrue();
        assertThat(factory.from(new AnonymousAuthenticationToken("key", "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")))).isAnonymous()).isTrue();
        assertThat(factory.from(unauthenticated).isAnonymous()).isTrue();
        assertThat(factory.from(unauthenticated).isPrivileged()).isFalse();
    }

    @Test
    void theProfileIdComesFromTheProfileAuthorityOnly() {
        UUID profile = UUID.fromString("00000000-0000-4000-8000-0000000000e1");
        TestingAuthenticationToken signedIn = new TestingAuthenticationToken("tester42", "n/a", List.of(
                new SimpleGrantedAuthority("ROLE_PLAYER"), new ProfileAuthority(profile)));

        OperativeCaller caller = factory.from(signedIn);

        assertThat(caller.profileId()).isEqualTo(profile);
        assertThat(caller.owns(profile)).isTrue();
        assertThat(caller.roles()).containsExactly("PLAYER");
    }

    @Test
    void anAuthorityStringNamedLikeTheProfileAuthorityGivesNoProfile() {
        TestingAuthenticationToken forged = new TestingAuthenticationToken("tester42", "n/a", List.of(
                new SimpleGrantedAuthority("ROLE_PLAYER"),
                new SimpleGrantedAuthority("TORG_USER_PROFILE")));

        OperativeCaller caller = factory.from(forged);

        assertThat(caller.profileId()).isNull();
        assertThat(caller.owns(UUID.randomUUID())).isFalse();
    }

    @Test
    void theFactoryNeedsTheReaderOfTheProfile() {
        assertThatNullPointerException().isThrownBy(() -> new OperativeCallerFactory(null));
    }
}
