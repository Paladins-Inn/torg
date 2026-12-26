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
        // The rules of the shared profile belong to torg-security: the DCIS no longer checks the name or the email.
        assertThat(policy.violationsOf(profile().toBuilder().email(null).name(null).build())).isEmpty();
    }

    @Test
    void aProfileNeverBlocksItself() {
        UserProfile profile = profile();

        assertThat(policy.violationsOf(profile.toBuilder().blacklist(Set.of(profile.getId())).build()))
                .containsExactly(Violation.of("blacklist", UserProfilePolicy.BLACKLIST_SELF));
    }
}
