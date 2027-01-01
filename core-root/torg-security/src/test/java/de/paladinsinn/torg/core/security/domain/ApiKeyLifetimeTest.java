/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.Period;
import java.util.Arrays;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/** The maximum lifetimes of the API keys (ADR-061). Adapted from the DCIS test {@code ApiKeyLifetimeTest}. */
class ApiKeyLifetimeTest {
    private final ApiKeyLifetime lifetime = new ApiKeyLifetime(Period.ofYears(2), Period.ofMonths(3), Set.of("admin"));

    @Test
    void privilegedRolesGetTheShorterLifetime() {
        Instant from = Instant.parse("2026-12-24T10:00:00Z");
        assertThat(lifetime.isPrivileged(Set.of("admin"))).isTrue();
        assertThat(lifetime.isPrivileged(Arrays.asList(null, "editors/SYN-A"))).isFalse();
        assertThat(lifetime.isPrivileged(null)).isFalse();
        assertThat(lifetime.maximum(Set.of("admin"))).isEqualTo(Period.ofMonths(3));
        assertThat(lifetime.maximum(Set.of())).isEqualTo(Period.ofYears(2));
        assertThat(lifetime.latestExpiry(Set.of("admin"), from)).isEqualTo(Instant.parse("2027-03-24T10:00:00Z"));
        assertThat(lifetime.latestExpiry(null, from)).isEqualTo(Instant.parse("2028-12-24T10:00:00Z"));
    }

    @Test
    void lifetimesArePositive() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ApiKeyLifetime(Period.ZERO, Period.ofDays(1), null));
        assertThatIllegalArgumentException().isThrownBy(() -> new ApiKeyLifetime(Period.ofDays(1),
                Period.ofDays(-1), null));
        assertThatNullPointerException().isThrownBy(() -> new ApiKeyLifetime(null, Period.ofDays(1), null));
        assertThatNullPointerException().isThrownBy(() -> new ApiKeyLifetime(Period.ofDays(1), null, null));
        assertThat(new ApiKeyLifetime(Period.ofDays(1), Period.ofDays(1), null).privilegedRoles()).isEmpty();
    }
    @Test
    void aFamilyMakesEveryScopedRoleOfItPrivileged() {
        var families = new ApiKeyLifetime(Period.ofYears(2), Period.ofMonths(3), Set.of("orga", "orga/*", "judge/*"));

        assertThat(families.isPrivileged(Set.of("orga/syn-campaign"))).isTrue();
        assertThat(families.isPrivileged(Set.of("judge/syn-campaign"))).isTrue();
        assertThat(families.isPrivileged(Set.of("judge"))).isFalse();
        assertThat(families.isPrivileged(Set.of("organiser/syn-campaign", "editor/orga/x"))).isFalse();
        assertThat(families.maximum(Set.of("orga/syn-campaign"))).isEqualTo(Period.ofMonths(3));
    }

}
