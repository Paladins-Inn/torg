/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.service.HmacSecretDigest;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The API keys (ADR-061, ADR-064): the configurable form, the secret that never shows, the digest, effective roles,
 * expiry, changes, and the last use. Adapted from the DCIS test {@code ApiKeyTest}; a key without expiry (first DCIS
 * version) does not exist here. All data is synthetic.
 */
class ApiKeyTest {
    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-000000000611");
    private static final ApiKeyFormat FORMAT = new ApiKeyFormat("codex_");
    private static final SecretDigest DIGEST = new HmacSecretDigest(Map.of("k1", Fixtures.KEY), "k1",
            HmacSecretDigest.API_KEY_CONTEXT);

    private final MovingClock clock = new MovingClock();

    @Test
    void aGeneratedSecretHasTheConfiguredForm() {
        ApiKeySecret secret = FORMAT.generate(new SecureRandom());

        assertThat(secret.value()).matches("codex_[0-9a-f]{8}_[A-Za-z0-9_-]{43}");
        assertThat(secret.prefix()).hasSize(14).isEqualTo(secret.value().substring(0, 14));
        assertThat(secret.toString()).isEqualTo("ApiKeySecret[REDACTED]");
        assertThat(FORMAT.parse(secret.value())).contains(secret);
        assertThat(FORMAT.marker()).isEqualTo("codex_");
    }

    @Test
    void onlyKeysOfTheConfiguredFormAreParsed() {
        String other = new ApiKeyFormat("dcis_").generate(new SecureRandom()).value();
        for (String text : Arrays.asList(null, "", other, "codex_0000abcd_short", "Bearer x")) {
            assertThat(FORMAT.parse(text)).as(String.valueOf(text)).isEmpty();
        }
        for (String marker : Arrays.asList(null, "codex", "Codex_", "_", "a".repeat(24) + "_")) {
            assertThatIllegalArgumentException().isThrownBy(() -> new ApiKeyFormat(marker));
        }
        assertThatIllegalArgumentException().isThrownBy(() -> new ApiKeySecret("abc", 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new ApiKeySecret("abc", 3));
        assertThatNullPointerException().isThrownBy(() -> new ApiKeySecret(null, 1));
    }

    @Test
    void anIssuedKeyKeepsOnlyPrefixAndDigest() {
        ApiKeySecret secret = FORMAT.generate(new SecureRandom());
        Instant expires = MovingClock.START.plus(Duration.ofDays(30));

        ApiKey key = ApiKey.issue(UUID.randomUUID(), OWNER, secret, DIGEST, " syn tool ",
                Arrays.asList("editors/SYN-A", null), expires, clock);

        assertThat(key.getPrefix()).isEqualTo(secret.prefix());
        assertThat(key.getSecretHash()).matches("[0-9a-f]{64}");
        assertThat(key.getDigestKeyId()).isEqualTo("k1");
        assertThat(key.getDescription()).isEqualTo("syn tool");
        assertThat(key.getRoles()).containsExactly("editors/SYN-A");
        assertThat(key.getRateLimit()).isEqualTo(ApiKey.UNLIMITED);
        assertThat(key.isRateLimited()).isFalse();
        assertThat(key.getCreated()).isEqualTo(MovingClock.START);
        assertThat(key.toString()).doesNotContain(secret.value(), key.getSecretHash());
        assertThat(key.matches(secret, DIGEST)).isTrue();
        assertThat(key.matches(FORMAT.generate(new SecureRandom()), DIGEST)).isFalse();
        ApiKeySecret samePrefix = new ApiKeySecret(secret.prefix() + "_" + "B".repeat(43), secret.prefixLength());
        assertThat(key.matches(samePrefix, DIGEST)).isFalse();
    }

    @Test
    void aKeyExpiresAtItsExpiryAndUsesOnlyTheRolesTheOwnerHolds() {
        Instant expires = MovingClock.START.plus(Duration.ofDays(1));
        ApiKey key = ApiKey.issue(UUID.randomUUID(), OWNER, FORMAT.generate(new SecureRandom()), DIGEST, "d",
                Set.of("admin", "editors/SYN-A"), expires, clock);

        assertThat(key.isExpired(expires.minusSeconds(1))).isFalse();
        assertThat(key.isExpired(expires)).isTrue();
        assertThat(key.effectiveRoles(Set.of("editors/SYN-A", "chief-editor"))).containsExactly("editors/SYN-A");
        assertThat(key.effectiveRoles(null)).isEmpty();
    }

    @Test
    void theOwnerChangesDetailsAndAnAdminTheRateLimit() {
        ApiKey key = ApiKey.issue(UUID.randomUUID(), OWNER, FORMAT.generate(new SecureRandom()), DIGEST, "d", null,
                MovingClock.START.plus(Duration.ofDays(1)), clock);
        clock.advance(Duration.ofMinutes(5));

        ApiKey changed = key.withDetails(" new ", Set.of("admin"), MovingClock.START.plus(Duration.ofDays(2)), clock)
                .withRateLimit(10, clock);

        assertThat(changed.getDescription()).isEqualTo("new");
        assertThat(changed.getRoles()).containsExactly("admin");
        assertThat(changed.isRateLimited()).isTrue();
        assertThat(changed.getModified()).isAfter(key.getModified());
        assertThat(changed.withDetails(null, null, null, clock).getDescription()).isNull();
        assertThat(ApiKey.builder().build().getRoles()).isEmpty();
    }

    @Test
    void theLastUseChangesAtMostOncePerMinute() {
        ApiKey key = ApiKey.issue(UUID.randomUUID(), OWNER, FORMAT.generate(new SecureRandom()), DIGEST, "d", null,
                MovingClock.START.plus(Duration.ofDays(1)), clock);
        Instant now = MovingClock.START;

        assertThat(key.needsUsageUpdate(now)).isTrue();
        ApiKey used = key.usedAt(now);
        assertThat(used.getLastUsed()).isEqualTo(now);
        assertThat(used.needsUsageUpdate(now.plusSeconds(59))).isFalse();
        assertThat(used.needsUsageUpdate(now.plusSeconds(60))).isTrue();
    }
}
