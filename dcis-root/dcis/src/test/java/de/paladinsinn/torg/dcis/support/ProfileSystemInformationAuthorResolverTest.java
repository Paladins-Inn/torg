/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.dcis.api.security.ApiKeyAuthenticationToken;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The author of a system information written through the REST API is the name of the user profile that the claims
 * {@code iss} and {@code sub} identify (ADR-059, ADR-056); all users are synthetic.
 */
class ProfileSystemInformationAuthorResolverTest {
    private static final String ISSUER = "https://sso.test.invalid/realms/syn";
    private static final String SUBJECT = "sub-syn-admin";

    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final ProfileSystemInformationAuthorResolver resolver =
            new ProfileSystemInformationAuthorResolver(new OperativeCallerFactory(), profiles);

    private static JwtAuthenticationToken bearer() {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").issuer(ISSUER).subject(SUBJECT)
                .claim("preferred_username", "syn-admin").build();
        return new JwtAuthenticationToken(jwt, AuthorityUtils.createAuthorityList("ROLE_ADMIN"), SUBJECT);
    }

    private void profile(final String name) {
        when(profiles.findOwn(argThat(caller -> ISSUER.equals(caller.issuer())
                && SUBJECT.equals(caller.subject())))).thenReturn(
                Optional.of(UserProfile.builder().id(UUID.randomUUID()).name(name).build()));
    }

    @Test
    void aBearerTokenIsNamedByTheProfileOfIssuerAndSubject() {
        profile("SYN Admin");

        assertThat(resolver.authorName(bearer())).isEqualTo("SYN Admin");
    }

    @Test
    void anApiKeyIsNamedByTheSameProfile() {
        profile("SYN Admin");
        var signIn = new ApiKeySignIn(UUID.randomUUID(), "syn-1234", UUID.randomUUID(), "syn-admin", ISSUER,
                SUBJECT, Set.of(UserRole.ADMIN), 60);

        assertThat(resolver.authorName(new ApiKeyAuthenticationToken(signIn))).isEqualTo("SYN Admin");
    }

    @Test
    void aUserWithoutAProfileIsNamedByTheLogin() {
        when(profiles.findOwn(argThat(caller -> true))).thenReturn(Optional.empty());

        assertThat(resolver.authorName(bearer())).isEqualTo(SUBJECT);
    }

    @Test
    void aBlankProfileNameIsNamedByTheLogin() {
        profile(" ");

        assertThat(resolver.authorName(bearer())).isEqualTo(SUBJECT);
    }

    @Test
    void aLoginWithoutClaimsIsNamedByTheLogin() {
        when(profiles.findOwn(argThat(caller -> true))).thenReturn(Optional.empty());

        assertThat(resolver.authorName(new TestingAuthenticationToken("jane", "n/a", "ROLE_ADMIN")))
                .isEqualTo("jane");
    }
}
