/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeySignIn;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The authentication and the principal of a request with an API key (ADR-061, ADR-064), adapted from the DCIS tests
 * {@code ApiKeyAuthenticationTokenTest} and {@code ApiKeyAuthenticationTokenEqualsTest}.
 */
class ApiKeyAuthenticationTokenTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000621");
    private static final UUID KEY = UUID.fromString("00000000-0000-4000-8000-000000000622");

    private static ApiKeyAuthenticationToken token(final UUID key, final String issuer, final String subject,
                                                   final Set<String> roles) {
        return new ApiKeyAuthenticationToken(new ApiKeySignIn(key, "codex_0000abcd", PROFILE, "syn-user", issuer,
                subject, roles, -1), Fixtures.catalogue());
    }

    private static ApiKeyAuthenticationToken token(final String issuer, final String subject,
                                                   final Set<String> roles) {
        return token(KEY, issuer, subject, roles);
    }

    @Test
    void thePrincipalOffersTheIdentityOfTheProfileAsClaims() {
        ApiKeyAuthenticationToken token = token("https://sso.example.invalid/realms/syn", "sub-syn",
                Set.of(Fixtures.ADMIN));

        ApiKeyPrincipal principal = token.getPrincipal();
        assertThat(principal.getName()).isEqualTo("syn-user");
        assertThat(principal.profileId()).isEqualTo(PROFILE);
        assertThat(principal.keyId()).isEqualTo(KEY);
        assertThat(principal.prefix()).isEqualTo("codex_0000abcd");
        assertThat(principal.getClaims()).containsOnlyKeys("iss", "sub")
                .containsEntry("iss", "https://sso.example.invalid/realms/syn").containsEntry("sub", "sub-syn");
        assertThat(token.getAuthorities()).hasSize(2);
    }

    @Test
    void aProfileWithoutIdentityHasNoClaims() {
        ApiKeyAuthenticationToken token = token(null, null, Set.of());

        assertThat(token.getPrincipal().getClaims()).isEmpty();
        assertThat(token.getAuthorities()).singleElement().isEqualTo(new UserProfileAuthority(PROFILE));
    }

    @Test
    void equalityFollowsKeyPrincipalAndAuthorities() {
        ApiKeyAuthenticationToken first = token("i", "s", Set.of(Fixtures.CHIEF));
        ApiKeyAuthenticationToken same = token("i", "s", Set.of(Fixtures.CHIEF));
        ApiKeyAuthenticationToken other = token("i", "t", Set.of(Fixtures.CHIEF));
        ApiKeyAuthenticationToken otherRoles = token("i", "s", Set.of());
        ApiKeyAuthenticationToken otherKey = token(UUID.fromString("00000000-0000-4000-8000-000000000633"), "i", "s",
                Set.of(Fixtures.CHIEF));

        assertThat(first).isEqualTo(same).hasSameHashCodeAs(same).isNotEqualTo(other).isNotEqualTo(otherRoles)
                .isNotEqualTo(otherKey).isNotEqualTo("syn-user");
    }

    @Test
    void thePrincipalNeedsNameProfileAndKey() {
        assertThatThrownBy(() -> new ApiKeyPrincipal(null, PROFILE, KEY, "p", null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ApiKeyPrincipal("n", null, KEY, "p", null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ApiKeyPrincipal("n", PROFILE, null, "p", null, null))
                .isInstanceOf(NullPointerException.class);
    }
}
