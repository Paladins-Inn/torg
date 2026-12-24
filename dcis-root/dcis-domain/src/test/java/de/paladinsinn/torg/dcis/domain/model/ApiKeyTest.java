/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The API key of a user profile (ADR-061): the secret, its prefix and hash, the expiry, and the time of the last use.
 */
class ApiKeyTest {
    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final OffsetDateTime NOW_UTC = OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC);
    private static final ApiKeyDigest SHA = ApiKeyDigest.sha256();
    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-000000000611");

    @Test
    void aGeneratedSecretHasTheFormPrefixAndHash() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());

        assertThat(secret.value()).hasSize(ApiKeySecret.LENGTH).startsWith(ApiKeySecret.MARKER)
                .matches("dcis_[0-9a-f]{8}_[A-Za-z0-9_-]{43}");
        assertThat(secret.prefix()).hasSize(ApiKeySecret.PREFIX_LENGTH).isEqualTo(secret.value().substring(0, 13));
        assertThat(secret.hash()).hasSize(64).matches("[0-9a-f]{64}").doesNotContain(secret.value());
        assertThat(secret.matches(secret.hash())).isTrue();
        assertThat(secret.matches(ApiKeySecret.generate(new SecureRandom()).hash())).isFalse();
        assertThat(secret.matches(null)).isFalse();
        assertThat(ApiKeySecret.generate(new SecureRandom())).isNotEqualTo(secret);
    }

    @Test
    void theSecretNeverShowsInTheTextOfTheObject() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());

        assertThat(secret.toString()).isEqualTo("ApiKeySecret[REDACTED]").doesNotContain(secret.value());
    }

    @Test
    void onlyKeysOfTheDcisFormAreParsed() {
        String valid = ApiKeySecret.generate(new SecureRandom()).value();

        assertThat(ApiKeySecret.parse(valid)).map(ApiKeySecret::value).contains(valid);
        assertThat(ApiKeySecret.parse(null)).isEmpty();
        assertThat(ApiKeySecret.parse("")).isEmpty();
        assertThat(ApiKeySecret.parse(valid + "x")).isEmpty();
        assertThat(ApiKeySecret.parse("xcis_" + valid.substring(5))).isEmpty();
        assertThat(ApiKeySecret.parse("dcis_0000000G_" + valid.substring(14))).isEmpty();
        assertThatThrownBy(() -> new ApiKeySecret("no key")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageNotContaining("no key");
        assertThatThrownBy(() -> new ApiKeySecret(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void anUnknownDigestAlgorithmFailsLoudly() {
        assertThatThrownBy(() -> ApiKeySecret.hashOf("syn", "NO-SUCH-DIGEST"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("NO-SUCH-DIGEST");
    }

    @Test
    void anIssuedKeyKeepsOnlyPrefixAndHash() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());

        ApiKey key = ApiKey.issue(OWNER, secret, SHA, "  SYN build server  ",
                Set.of(UserRole.HANDLER), NOW_UTC.plusDays(30), CLOCK);

        assertThat(key.getId()).isNotNull();
        assertThat(key.getVersion()).isNull();
        assertThat(key.getOwnerProfileId()).isEqualTo(OWNER);
        assertThat(key.getPrefix()).isEqualTo(secret.prefix());
        assertThat(key.getSecretHash()).isEqualTo(secret.hash());
        assertThat(key.getDescription()).isEqualTo("SYN build server");
        assertThat(key.getRoles()).containsExactly(UserRole.HANDLER);
        assertThat(key.getRateLimit()).isEqualTo(ApiKey.UNLIMITED);
        assertThat(key.isRateLimited()).isFalse();
        assertThat(key.getExpires()).isEqualTo(NOW_UTC.plusDays(30));
        assertThat(key.getCreated()).isEqualTo(NOW_UTC);
        assertThat(key.getModified()).isEqualTo(NOW_UTC);
        assertThat(key.getLastUsed()).isNull();
        assertThat(key.toString()).doesNotContain(secret.hash()).doesNotContain(secret.value());
        assertThat(key.matches(secret, SHA)).isTrue();
        ApiKey bare = ApiKey.issue(OWNER, secret, SHA, null, null, null, CLOCK);
        assertThat(bare.getDescription()).isNull();
        assertThat(bare.getRoles()).isEmpty();
    }

    @Test
    void anotherSecretDoesNotMatch() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKey key = ApiKey.issue(OWNER, secret, SHA, "SYN", Set.of(), null, CLOCK);
        ApiKeySecret other = ApiKeySecret.generate(new SecureRandom());
        // Same prefix, other secret part: the hash decides.
        ApiKeySecret samePrefix = new ApiKeySecret(secret.prefix() + other.value().substring(13));

        assertThat(key.matches(other, SHA)).isFalse();
        assertThat(key.matches(samePrefix, SHA)).isFalse();
    }

    @Test
    void aKeyExpiresAtItsExpiry() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKey key = ApiKey.issue(OWNER, secret, SHA, "SYN", Set.of(), NOW_UTC.plusHours(1), CLOCK);

        assertThat(key.expiresAt(ApiKeyLifetime.DEFAULT)).isEqualTo(NOW_UTC.plusHours(1));
        assertThat(key.isExpired(NOW_UTC, ApiKeyLifetime.DEFAULT)).isFalse();
        assertThat(key.isExpired(NOW_UTC.plusHours(1), ApiKeyLifetime.DEFAULT)).isTrue();
        assertThat(key.isExpired(NOW_UTC.plusHours(2), ApiKeyLifetime.DEFAULT)).isTrue();
    }

    @Test
    void aKeyWithoutExpiryExpiresAtItsCreationPlusTheMaximumOfItsRoles() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKey standard = ApiKey.issue(OWNER, secret, SHA, "SYN", Set.of(UserRole.COMMANDER), null, CLOCK);
        ApiKey privileged = ApiKey.issue(OWNER, secret, SHA, "SYN", Set.of(UserRole.HANDLER, UserRole.JUDGE), null,
                CLOCK);

        assertThat(standard.expiresAt(ApiKeyLifetime.DEFAULT)).isEqualTo(NOW_UTC.plusYears(2));
        assertThat(standard.isExpired(NOW_UTC.plusYears(2).minusSeconds(1), ApiKeyLifetime.DEFAULT)).isFalse();
        assertThat(standard.isExpired(NOW_UTC.plusYears(2), ApiKeyLifetime.DEFAULT)).isTrue();
        assertThat(privileged.expiresAt(ApiKeyLifetime.DEFAULT)).isEqualTo(NOW_UTC.plusMonths(3));
        assertThat(privileged.isExpired(NOW_UTC.plusMonths(3), ApiKeyLifetime.DEFAULT)).isTrue();
    }

    @Test
    void aRequestUsesOnlyTheRolesOfTheKeyThatTheOwnerStillHolds() {
        ApiKey key = ApiKey.issue(OWNER, ApiKeySecret.generate(new SecureRandom()), SHA, "SYN",
                Set.of(UserRole.HANDLER, UserRole.JUDGE), NOW_UTC.plusDays(1), CLOCK);

        assertThat(key.effectiveRoles(Set.of(UserRole.HANDLER, UserRole.COMMANDER)))
                .containsExactly(UserRole.HANDLER);
        assertThat(key.effectiveRoles(Set.of(UserRole.HANDLER, UserRole.JUDGE, UserRole.ADMIN)))
                .containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.JUDGE);
        assertThat(key.effectiveRoles(null)).isEmpty();
        assertThatThrownBy(() -> key.getRoles().add(UserRole.ADMIN)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theOwnerChangesDescriptionRolesAndExpiryAndAnAdminTheRateLimit() {
        ApiKey key = ApiKey.issue(OWNER, ApiKeySecret.generate(new SecureRandom()), SHA, "SYN",
                Set.of(UserRole.HANDLER), NOW_UTC.plusDays(1), CLOCK);
        Clock later = Clock.offset(CLOCK, java.time.Duration.ofHours(1));

        ApiKey changed = key.withDetails("  SYN renamed  ", Set.of(UserRole.ORGA), NOW_UTC.plusDays(60), later);

        assertThat(changed.getDescription()).isEqualTo("SYN renamed");
        assertThat(changed.getRoles()).containsExactly(UserRole.ORGA);
        assertThat(changed.getExpires()).isEqualTo(NOW_UTC.plusDays(60));
        assertThat(changed.getModified()).isEqualTo(NOW_UTC.plusHours(1));
        assertThat(changed.getCreated()).isEqualTo(NOW_UTC);
        assertThat(changed.getSecretHash()).isEqualTo(key.getSecretHash());
        assertThat(changed).isEqualTo(key);
        assertThat(key.withDetails(null, null, null, later).getRoles()).isEmpty();

        ApiKey limited = key.withRateLimit(60, later);
        assertThat(limited.getRateLimit()).isEqualTo(60);
        assertThat(limited.isRateLimited()).isTrue();
        assertThat(limited.getModified()).isEqualTo(NOW_UTC.plusHours(1));
        assertThat(key.withRateLimit(0, later).isRateLimited()).isFalse();
    }

    @Test
    void theLastUseChangesAtMostOncePerMinute() {
        ApiKey key = ApiKey.issue(OWNER, ApiKeySecret.generate(new SecureRandom()), SHA, "SYN", Set.of(), null,
                CLOCK);

        assertThat(key.needsUsageUpdate(NOW_UTC)).as("never used").isTrue();
        ApiKey used = key.usedAt(NOW_UTC);
        assertThat(used.getLastUsed()).isEqualTo(NOW_UTC);
        assertThat(used.needsUsageUpdate(NOW_UTC.plusSeconds(59))).isFalse();
        assertThat(used.needsUsageUpdate(NOW_UTC.plusSeconds(60))).isTrue();
        assertThat(used).isEqualTo(key);
    }
}
