/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A locked or closed user profile owns nothing (ADR-064), even if the session still carries the ownership of an
 * earlier library sync; an active profile keeps its ownership. Both states use the same ownership authorities, so the
 * outputs differ only by the state of the profile (constitution VIII).
 */
class ProductOwnershipResolverInactiveProfileTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    private final ProductOwnershipResolver resolver = new ProductOwnershipResolver();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anActiveProfileKeepsItsOwnership() {
        signIn(true);

        assertThat(resolver.resolve()).containsExactly("delphi-missions-aysle");
    }

    @Test
    void aLockedOrClosedProfileOwnsNothing() {
        signIn(false);

        assertThat(resolver.resolve()).isEmpty();
        assertThat(resolver.current().codexIds()).doesNotContain("delphi-missions-aysle");
    }

    private static void signIn(final boolean active) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("user",
                null, List.of(new UserProfileAuthority(PROFILE, active), new SimpleGrantedAuthority("ROLE_delphi-missions-aysle"))));
    }
}
