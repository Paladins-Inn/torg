/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class UserProfilePolicyTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private final UserProfilePolicy policy = new UserProfilePolicy();

    private static UserProfile profile() {
        return UserProfile.newFor("https://sso.example.invalid/realms/syn", "syn-subject", "syn-user", "SYN User",
                "syn@example.invalid", Set.of(), CLOCK);
    }

    @Test
    void aValidProfileHasNoViolations() {
        assertThat(policy.violationsOf(profile())).isEmpty();
        assertThat(policy.violationsOf(profile().toBuilder().email(null).discordId("123456789012345678").build()))
                .isEmpty();
    }

    @Test
    void theNameIsRequiredAndLimited() {
        assertThat(policy.violationsOf(profile().toBuilder().name(null).build()))
                .containsExactly(Violation.of("name", Violation.REQUIRED));
        assertThat(policy.violationsOf(profile().toBuilder().name(" ").build()))
                .containsExactly(Violation.of("name", Violation.REQUIRED));
        assertThat(policy.violationsOf(profile().toBuilder().name("n".repeat(101)).build()))
                .containsExactly(Violation.of("name", Violation.LENGTH, 1, 100));
    }

    @Test
    void emailAndDiscordIdAreLimited() {
        assertThat(policy.violationsOf(profile().toBuilder().email("e".repeat(255)).build()))
                .containsExactly(Violation.of("email", Violation.LENGTH, 0, 254));
        assertThat(policy.violationsOf(profile().toBuilder().discordId("1".repeat(33)).build()))
                .containsExactly(Violation.of("discordId", Violation.LENGTH, 0, 32));
    }

    @Test
    void aProfileNeverBlocksItself() {
        UserProfile profile = profile();

        assertThat(policy.violationsOf(profile.toBuilder().blacklist(Set.of(profile.getId())).build()))
                .containsExactly(Violation.of("blacklist", UserProfilePolicy.BLACKLIST_SELF));
    }

    @Test
    void theBaseRoleIsNeverRemoved() {
        assertThat(policy.violationsOfRoles(Set.of(UserRole.HANDLER, UserRole.ADMIN))).isEmpty();
        assertThat(policy.violationsOfRoles(Set.of(UserRole.ADMIN)))
                .containsExactly(Violation.of("roles", UserProfilePolicy.BASE_ROLE_REQUIRED));
        assertThat(policy.violationsOfRoles(null))
                .containsExactly(Violation.of("roles", UserProfilePolicy.BASE_ROLE_REQUIRED));
    }
}
