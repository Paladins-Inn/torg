/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static de.paladinsinn.security.SecurityTestFixtures.CUSTOMER_ID;
import static de.paladinsinn.security.SecurityTestFixtures.names;
import static de.paladinsinn.security.SecurityTestFixtures.token;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ApiKeyAuthenticationToken} factory states and credential erasure.
 */
class ApiKeyAuthenticationTokenTest {

    @Test
    void unauthenticatedTokenCarriesRawKeyWithoutAuthorities() {
        ApiKeyAuthenticationToken token = ApiKeyAuthenticationToken.unauthenticated("raw-key");

        assertThat(token.isAuthenticated()).isFalse();
        assertThat(token.getPrincipal()).isEqualTo("raw-key");
        assertThat(token.getCredentials()).isEqualTo("raw-key");
        assertThat(token.getAuthorities()).isEmpty();

        token.eraseCredentials();

        assertThat(token.getCredentials()).isNull();
        assertThat(token.getPrincipal()).isEqualTo("raw-key");
    }

    @Test
    void authenticatedTokenExposesOwnershipAuthoritiesAndNoCredentials() {
        DriveThruUserDetails details = new DriveThruUserDetails(token(CUSTOMER_ID), List.of(CORE));

        ApiKeyAuthenticationToken token = ApiKeyAuthenticationToken.authenticated(details);

        assertThat(token.isAuthenticated()).isTrue();
        assertThat(token.getPrincipal()).isSameAs(details);
        assertThat(token.getCredentials()).isNull();
        assertThat(token.getName()).isEqualTo(CUSTOMER_ID);
        assertThat(names(token.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
    }

    @Test
    void readerDetailsAreThePrincipalOfAnAuthenticatedTokenOnly() {
        DriveThruUserDetails details = new DriveThruUserDetails(token(CUSTOMER_ID), List.of(CORE));
        DriveThruUserDetails other = new DriveThruUserDetails(token(CUSTOMER_ID), List.of());

        ApiKeyAuthenticationToken token = ApiKeyAuthenticationToken.authenticated(details);
        ApiKeyAuthenticationToken changed = token.withReaderDetails(other);

        assertThat(ApiKeyAuthenticationToken.unauthenticated("raw-key").readerDetails()).isNull();
        assertThat(token.readerDetails()).isSameAs(details);
        assertThat(changed.readerDetails()).isSameAs(other);
        assertThat(changed.isAuthenticated()).isTrue();
        assertThat(names(changed.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
    }
}
