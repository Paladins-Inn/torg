/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.Period;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The maximum lifetimes of the API keys (ADR-061): two years for keys with only {@code HANDLER}, {@code COMMANDER}, or
 * no role, three months for keys with {@code JUDGE}, {@code ADMIN}, or {@code ORGA}; both configurable and positive.
 * The digest of a key compares in constant time and refuses a missing stored digest.
 */
class ApiKeyLifetimeTest {
    private static final OffsetDateTime FROM = OffsetDateTime.parse("2026-12-24T10:00:00Z");

    @Test
    void theDefaultsAreTwoYearsAndThreeMonths() {
        assertThat(ApiKeyLifetime.DEFAULT.standard()).isEqualTo(Period.ofYears(2));
        assertThat(ApiKeyLifetime.DEFAULT.privileged()).isEqualTo(Period.ofMonths(3));
    }

    @Test
    void judgeAdminAndOrgaMakeAKeyPrivileged() {
        assertThat(ApiKeyLifetime.isPrivileged(null)).isFalse();
        assertThat(ApiKeyLifetime.isPrivileged(Set.of())).isFalse();
        assertThat(ApiKeyLifetime.isPrivileged(Set.of(UserRole.HANDLER, UserRole.COMMANDER))).isFalse();
        assertThat(ApiKeyLifetime.isPrivileged(Set.of(UserRole.HANDLER, UserRole.JUDGE))).isTrue();
        assertThat(ApiKeyLifetime.isPrivileged(Set.of(UserRole.ADMIN))).isTrue();
        assertThat(ApiKeyLifetime.isPrivileged(Set.of(UserRole.ORGA))).isTrue();
    }

    @Test
    void theMaximumDependsOnTheRoles() {
        ApiKeyLifetime lifetime = new ApiKeyLifetime(Period.ofYears(1), Period.ofDays(30));

        assertThat(lifetime.maximum(Set.of())).isEqualTo(Period.ofYears(1));
        assertThat(lifetime.maximum(null)).isEqualTo(Period.ofYears(1));
        assertThat(lifetime.maximum(Set.of(UserRole.ORGA))).isEqualTo(Period.ofDays(30));
        assertThat(lifetime.latestExpiry(Set.of(UserRole.COMMANDER), FROM)).isEqualTo(FROM.plusYears(1));
        assertThat(lifetime.latestExpiry(Set.of(UserRole.ADMIN), FROM)).isEqualTo(FROM.plusDays(30));
    }

    @Test
    void aLifetimeMustBePositive() {
        assertThatThrownBy(() -> new ApiKeyLifetime(Period.ZERO, Period.ofMonths(3)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("standard");
        assertThatThrownBy(() -> new ApiKeyLifetime(Period.ofYears(2), Period.ofDays(-1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("privileged");
        assertThatThrownBy(() -> new ApiKeyLifetime(null, Period.ofMonths(3)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ApiKeyLifetime(Period.ofYears(2), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void thePlainDigestHasNoKeyIdAndComparesWithTheStoredDigest() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKeyDigest digest = ApiKeyDigest.sha256();

        ApiKeyDigest.Digest computed = digest.digest(secret);
        assertThat(computed.keyId()).isNull();
        assertThat(computed.value()).isEqualTo(secret.hash()).hasSize(64);
        assertThat(computed.toString()).doesNotContain(secret.hash()).contains("REDACTED");
        assertThat(digest.matches(secret, null, secret.hash())).isTrue();
        assertThat(digest.matches(secret, "k1", secret.hash())).as("a keyed digest is no plain hash").isFalse();
        assertThat(digest.matches(secret, null, ApiKeySecret.generate(new SecureRandom()).hash())).isFalse();
        assertThat(digest.matches(secret, null, null)).isFalse();
        assertThat(ApiKeyDigest.equalInConstantTime("ab", "ab")).isTrue();
        assertThat(ApiKeyDigest.equalInConstantTime("ab", "ac")).isFalse();
    }

    @Test
    void aKeyStoresTheKeyIdOfItsDigestAndMatchesWithIt() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKeyDigest keyed = new ApiKeyDigest() {
            @Override
            public Digest digest(final ApiKeySecret presented) {
                return new Digest("k1", "0".repeat(64));
            }

            @Override
            public boolean matches(final ApiKeySecret presented, final String keyId, final String stored) {
                return "k1".equals(keyId) && "0".repeat(64).equals(stored);
            }
        };

        ApiKey key = ApiKey.issue(UUID.randomUUID(), secret, keyed, "SYN", Set.of(), FROM,
                java.time.Clock.systemUTC());

        assertThat(key.getDigestKeyId()).isEqualTo("k1");
        assertThat(key.getSecretHash()).isEqualTo("0".repeat(64));
        assertThat(key.matches(secret, keyed)).isTrue();
        assertThat(key.matches(secret, ApiKeyDigest.sha256())).isFalse();
    }
}
