/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The DCIS reads the id of the shared user profile from the authority of torg-security, recognized by its type only
 * (ADR-056, ADR-064): an authority string with the same text gives no profile, and a locked or closed profile gives none.
 */
class SharedProfileAuthoritiesTest {
    private static final UUID PROFILE = UUID.fromString("90000000-0000-4000-8000-0000000000e2");

    @Test
    void theProfileComesFromTheAuthorityOfTorgSecurity() {
        assertThat(SharedProfileAuthorities.profileIdOf(List.of(new SimpleGrantedAuthority("ROLE_HANDLER"),
                new UserProfileAuthority(PROFILE)))).contains(PROFILE);
        assertThat(SharedProfileAuthorities.profileIdOf(List.of(new SimpleGrantedAuthority("ROLE_HANDLER"))))
                .isEmpty();
    }

    @Test
    void aForgedAuthorityStringGivesNoProfile() {
        OperativeCaller caller = new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf).from(
                new TestingAuthenticationToken("syn-user", "n/a", List.of(new SimpleGrantedAuthority("ROLE_JUDGE"),
                        new SimpleGrantedAuthority(UserProfileAuthority.AUTHORITY))));

        assertThat(caller.profileId()).isNull();
        assertThat(caller.roles()).containsExactly("JUDGE");
    }

    @Test
    void aLockedOrClosedProfileOwnsNothingInTheDcis() {
        assertThat(SharedProfileAuthorities.profileIdOf(List.of(new UserProfileAuthority(PROFILE, false)))).isEmpty();

        OperativeCaller caller = new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf).from(
                new TestingAuthenticationToken("syn-user", "n/a", List.of(new UserProfileAuthority(PROFILE, false))));
        assertThat(caller.profileId()).isNull();
        assertThat(caller.owns(PROFILE)).isFalse();
    }
}
