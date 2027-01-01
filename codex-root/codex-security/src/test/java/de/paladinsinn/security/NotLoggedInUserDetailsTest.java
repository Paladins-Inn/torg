/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.security;

import org.junit.jupiter.api.Test;

import static de.paladinsinn.security.SecurityTestFixtures.names;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link NotLoggedInUserDetails}: anonymous visitors receive exactly the free-tier
 * {@code ROLE_core-rulebook} authority.
 */
class NotLoggedInUserDetailsTest {

    @Test
    void anonymousPrincipalOwnsOnlyFreeTier() {
        NotLoggedInUserDetails details = NotLoggedInUserDetails.INSTANCE;

        assertThat(details.getUsername()).isEqualTo(NotLoggedInUserDetails.USERNAME);
        assertThat(details.getPassword()).isNull();
        assertThat(details.ownedCodexIds()).containsExactly(NotLoggedInUserDetails.FREE_PRODUCT_ID);
        assertThat(names(details.getAuthorities())).containsExactly("ROLE_" + NotLoggedInUserDetails.FREE_PRODUCT_ID);
        assertThat(details.toString())
                .isEqualTo("NotLoggedInUserDetails{username='Not Logged In', ownedCodexIds=[core-rulebook]}");
    }
}
