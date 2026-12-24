/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * New roles from a token or a manager are not verified at the identity provider, so the next API key request checks
 * them again (ADR-061). All data is synthetic.
 */
class UserProfileRolesVerifiedTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void changedRolesClearTheTimeOfTheLastRoleCheck() {
        UserProfile profile = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-syn", "syn",
                        "SYN", null, Set.of(UserRole.HANDLER, UserRole.JUDGE), CLOCK).toBuilder()
                .rolesVerified(OffsetDateTime.now(CLOCK)).build();

        UserProfile changed = profile.withRoles(Set.of(UserRole.HANDLER), CLOCK);

        assertThat(changed.getRolesVerified()).isNull();
        assertThat(changed.getRoles()).containsExactly(UserRole.HANDLER);
    }
}
