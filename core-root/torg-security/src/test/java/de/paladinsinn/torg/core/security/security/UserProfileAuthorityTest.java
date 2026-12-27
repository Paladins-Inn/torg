/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The active user profile in the authorities of an authentication (ADR-064). */
class UserProfileAuthorityTest {
    private static final UUID PROFILE = UUID.fromString("0f000000-0000-4000-8000-000000000003");

    @Test
    void onlyAnActiveProfileIsNamed() {
        assertThat(UserProfileAuthority.activeProfileId(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"),
                new UserProfileAuthority(PROFILE)))).contains(PROFILE);
        assertThat(UserProfileAuthority.activeProfileId(List.of(new UserProfileAuthority(PROFILE, false)))).isEmpty();
        assertThat(UserProfileAuthority.activeProfileId(List.of(
                new SimpleGrantedAuthority(UserProfileAuthority.AUTHORITY)))).as("recognized by its type").isEmpty();
    }
}
