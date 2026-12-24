/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The authentication and the principal of a request with an API key (ADR-061).
 */
class ApiKeyAuthenticationTokenTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000621");
    private static final UUID KEY = UUID.fromString("00000000-0000-4000-8000-000000000622");

    private static ApiKeySignIn signIn(final String issuer, final String subject, final Set<UserRole> roles) {
        return new ApiKeySignIn(KEY, "dcis_0000abcd", PROFILE, "syn-user", issuer, subject, roles);
    }

    @Test
    void thePrincipalOffersTheIdentityOfTheProfileAsClaims() {
        ApiKeyAuthenticationToken token = new ApiKeyAuthenticationToken(
                signIn("https://sso.example.invalid/realms/syn", "sub-syn", Set.of(UserRole.JUDGE)));

        ApiKeyPrincipal principal = token.getPrincipal();
        assertThat(principal.getName()).isEqualTo("syn-user");
        assertThat(principal.profileId()).isEqualTo(PROFILE);
        assertThat(principal.keyId()).isEqualTo(KEY);
        assertThat(principal.prefix()).isEqualTo("dcis_0000abcd");
        assertThat(principal.getClaims()).containsOnlyKeys("iss", "sub")
                .containsEntry("iss", "https://sso.example.invalid/realms/syn").containsEntry("sub", "sub-syn");
    }

    @Test
    void aProfileWithoutIdentityHasNoClaims() {
        ApiKeyAuthenticationToken token = new ApiKeyAuthenticationToken(signIn(null, null, Set.of()));

        assertThat(token.getPrincipal().getClaims()).isEmpty();
        assertThat(token.getAuthorities()).hasSize(1);
    }

    @Test
    void equalityFollowsPrincipalAndAuthorities() {
        ApiKeyAuthenticationToken first = new ApiKeyAuthenticationToken(signIn("i", "s", Set.of(UserRole.HANDLER)));
        ApiKeyAuthenticationToken same = new ApiKeyAuthenticationToken(signIn("i", "s", Set.of(UserRole.HANDLER)));
        ApiKeyAuthenticationToken other = new ApiKeyAuthenticationToken(signIn("i", "t", Set.of(UserRole.HANDLER)));
        ApiKeyAuthenticationToken otherRoles = new ApiKeyAuthenticationToken(signIn("i", "s", Set.of()));

        assertThat(first).isEqualTo(same).hasSameHashCodeAs(same).isNotEqualTo(other).isNotEqualTo(otherRoles)
                .isNotEqualTo("syn-user");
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
