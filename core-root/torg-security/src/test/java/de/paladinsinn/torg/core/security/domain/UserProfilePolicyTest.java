/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/** The rules of a user profile (ADR-064). Adapted from the DCIS test {@code UserProfilePolicyTest}. */
class UserProfilePolicyTest {
    private final UserProfilePolicy policy = new UserProfilePolicy(new ProfileExtensions(List.of(
            new ProfileAttributeDefinition("level", AttributeType.STRING, null, null, true, false, 10,
                    AttributeAccess.OWNER, AttributeAccess.OWNER))));

    private static UserProfile profile(final String name, final String email, final String zone) {
        return UserProfile.builder().id(UUID.randomUUID()).name(name).email(email).timeZone(zone)
                .attributes(Map.of("level", "x")).build();
    }

    @Test
    void aValidProfileHasNoViolations() {
        assertThat(policy.violationsOf(profile("Syn", "syn@example.invalid", "UTC"))).isEmpty();
        assertThat(policy.violationsOf(profile("Syn", null, null))).isEmpty();
        assertThat(policy.extensions()).isNotNull();
    }

    @Test
    void nameEmailTimeZoneAndAttributesAreChecked() {
        assertThat(policy.violationsOf(profile(null, null, "UTC"))).extracting(Violation::code)
                .containsExactly(Violation.REQUIRED);
        assertThat(policy.violationsOf(profile(" ", null, "UTC"))).extracting(Violation::code)
                .containsExactly(Violation.REQUIRED);
        assertThat(policy.violationsOf(profile("x".repeat(256), "ä".repeat(128), "Mars/Base")))
                .extracting(Violation::field).containsExactly("name", "email", "timeZone");
        assertThat(policy.violationsOf(UserProfile.builder().name("Syn").build())).extracting(Violation::field)
                .containsExactly("level");
    }

    @Test
    void theDriveThruRpgApiKeyAndTheDiscordIdAreChecked() {
        assertThat(policy.violationsOfDriveThruRpgApiKey("syn-key")).isEmpty();
        assertThat(policy.violationsOfDriveThruRpgApiKey(null)).extracting(Violation::code)
                .containsExactly(Violation.REQUIRED);
        assertThat(policy.violationsOfDriveThruRpgApiKey(" ")).extracting(Violation::code)
                .containsExactly(Violation.REQUIRED);
        assertThat(policy.violationsOfDriveThruRpgApiKey("ü".repeat(128))).extracting(Violation::code)
                .containsExactly(Violation.LENGTH);
        assertThat(UserProfilePolicy.isDiscordId("123456789012345678")).isTrue();
        assertThat(UserProfilePolicy.isDiscordId("1234")).isFalse();
        assertThat(UserProfilePolicy.isDiscordId(null)).isFalse();
        assertThatNullPointerException().isThrownBy(() -> new UserProfilePolicy(null));
    }

    @Test
    void timeZonesAndViolationsFollowTheirRules() {
        assertThat(TimeZoneIds.isKnown("Europe/Berlin")).isTrue();
        assertThat(TimeZoneIds.isKnown(null)).isFalse();
        assertThat(TimeZoneIds.isKnown("x".repeat(65))).isFalse();
        assertThat(TimeZoneIds.orUtc(" Europe/Berlin ")).isEqualTo("Europe/Berlin");
        assertThat(TimeZoneIds.orUtc(null)).isEqualTo("UTC");
        assertThat(new Violation("f", "c", null).args()).isEmpty();
        assertThat(Violation.of("f", "c", 1).args()).containsExactly(1);
    }
}
