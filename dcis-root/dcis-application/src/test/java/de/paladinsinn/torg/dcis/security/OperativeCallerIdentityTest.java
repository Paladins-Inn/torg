/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The caller carries the immutable OpenID Connect identity (issuer and subject) of its login, which decides the
 * ownership of a user profile (ADR-056). All identities are synthetic.
 */
class OperativeCallerIdentityTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000e3");
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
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
    void anOidcLoginGivesIssuerAndSubject() {
        OidcIdToken token = new OidcIdToken("token", Instant.parse("2026-12-21T10:00:00Z"),
                Instant.parse("2026-12-21T11:00:00Z"),
                Map.of("iss", ISSUER, "sub", "sub-syn", "preferred_username", "syn-user"));
        DefaultOidcUser user = new DefaultOidcUser(List.of(new OidcUserAuthority(token),
                new SimpleGrantedAuthority("ROLE_HANDLER"), new ProfileAuthority(PROFILE)), token, "preferred_username");
        TestingAuthenticationToken authentication = new TestingAuthenticationToken(user, "n/a",
                List.copyOf(user.getAuthorities()));

        OperativeCaller caller = factory.from(authentication);

        assertThat(caller.name()).isEqualTo("syn-user");
        assertThat(caller.roles()).containsExactly("HANDLER");
        assertThat(caller.issuer()).isEqualTo(ISSUER);
        assertThat(caller.subject()).isEqualTo("sub-syn");
        assertThat(caller.hasIdentity(ISSUER, "sub-syn")).isTrue();
        assertThat(caller.profileId()).isEqualTo(PROFILE);
    }

    @Test
    void aPrincipalWithoutClaimsHasNoIdentity() {
        OperativeCaller caller = factory.from(new TestingAuthenticationToken("syn-user", "n/a", "ROLE_HANDLER"));

        assertThat(caller.issuer()).isNull();
        assertThat(caller.subject()).isNull();
        assertThat(caller.profileId()).isNull();
    }
}
