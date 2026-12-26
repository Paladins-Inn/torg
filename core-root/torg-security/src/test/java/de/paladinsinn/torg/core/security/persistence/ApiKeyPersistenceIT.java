/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.ApiKeyFormat;
import de.paladinsinn.torg.core.security.domain.ApiKeySecret;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The persistence of the API keys against PostgreSQL (ADR-061, ADR-064), adapted from the DCIS test
 * {@code ApiKeyPersistenceIT}: the mapping validates against the changeset, the table holds only prefix and digest,
 * the history event commits with the change, the last use changes neither the version nor the time of the last change,
 * and deleting the profile deletes its keys. All data is synthetic.
 */
class ApiKeyPersistenceIT extends SecurityPersistenceTestSupport {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final PageRequest FIRST = new PageRequest(0, 10);

    @Autowired
    private ApiKeyPersistencePort adapter;
    @Autowired
    private UserProfilePersistencePort profiles;
    @Autowired
    private ProfileHistoryPersistencePort history;
    @Autowired
    private ApiKeyFormat format;
    @Autowired
    @Qualifier("torgApiKeyDigest")
    private SecretDigest digest;

    private UUID owner;

    @BeforeEach
    void createOwner() {
        UserProfile profile = newProfile("syn-owner", "admin", "chief-editor");
        owner = profiles.save(profile, event(profile.getId(), ProfileHistoryType.CREATED)).getId();
    }

    private ApiKey issue(final ApiKeySecret secret, final String description, final Clock clock,
                         final String... roles) {
        return ApiKey.issue(UUID.randomUUID(), owner, secret, digest, description, Set.of(roles),
                clock.instant().plus(Duration.ofDays(3)), clock);
    }

    private ApiKey create(final ApiKey key) {
        return adapter.create(key, event(owner, ProfileHistoryType.API_KEY_CREATED));
    }

    private int events() {
        return (int) history.findByProfile(owner, FIRST).totalElements();
    }

    @Test
    void aKeyRoundTripsWithoutItsSecret() {
        ApiKeySecret secret = format.generate(RANDOM);
        ApiKey stored = create(issue(secret, "SYN build server", CLOCK, "admin", "chief-editor"));

        ApiKey loaded = adapter.findById(stored.getId()).orElseThrow();
        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getOwnerProfileId()).isEqualTo(owner);
        assertThat(loaded.getPrefix()).isEqualTo(secret.prefix());
        assertThat(loaded.getSecretHash()).isEqualTo(stored.getSecretHash()).hasSize(64);
        assertThat(loaded.getDigestKeyId()).isEqualTo("test");
        assertThat(loaded.getRoles()).containsExactly("admin", "chief-editor");
        assertThat(loaded.getRateLimit()).isEqualTo(ApiKey.UNLIMITED);
        assertThat(loaded.getDescription()).isEqualTo("SYN build server");
        assertThat(loaded.getExpires()).isEqualTo(stored.getExpires());
        assertThat(loaded.getCreated()).isEqualTo(stored.getCreated());
        assertThat(loaded.getLastUsed()).isNull();
        assertThat(loaded.matches(secret, digest)).isTrue();
        assertThat(adapter.findByPrefix(secret.prefix())).containsExactly(loaded);
        assertThat(adapter.findByOwner(owner)).containsExactly(loaded);
        assertThat(adapter.findByOwner(UUID.randomUUID())).isEmpty();
        // The table never holds the secret.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_api_key WHERE secret_hash = ? OR prefix = ?"
                + " OR description = ?", Integer.class, secret.value(), secret.value(), secret.value())).isZero();
        assertThat(events()).isEqualTo(2);
    }

    @Test
    void aChangeStoresDescriptionRolesExpiryAndRateLimitAndKeepsTheRest() {
        ApiKey stored = create(issue(format.generate(RANDOM), "SYN", CLOCK, "admin"));
        Instant expires = now().plus(Duration.ofDays(9));

        ApiKey changed = adapter.update(stored.withDetails("SYN changed", Set.of("chief-editor"), expires, CLOCK)
                .withRateLimit(42, CLOCK).toBuilder().prefix("torg_ignored").secretHash("0".repeat(64)).build(),
                event(owner, ProfileHistoryType.API_KEY_CHANGED)).orElseThrow();

        ApiKey loaded = adapter.findById(stored.getId()).orElseThrow();
        assertThat(loaded).isEqualTo(changed);
        assertThat(loaded.getDescription()).isEqualTo("SYN changed");
        assertThat(loaded.getRoles()).containsExactly("chief-editor");
        assertThat(loaded.getExpires()).isEqualTo(expires);
        assertThat(loaded.getRateLimit()).isEqualTo(42);
        assertThat(loaded.getSecretHash()).isEqualTo(stored.getSecretHash());
        assertThat(loaded.getPrefix()).isEqualTo(stored.getPrefix());
        assertThat(loaded.getVersion()).isGreaterThan(stored.getVersion());
        assertThat(events()).isEqualTo(3);

        adapter.delete(loaded, event(owner, ProfileHistoryType.API_KEY_REVOKED));
        assertThat(adapter.update(loaded, event(owner, ProfileHistoryType.API_KEY_CHANGED))).isEmpty();
        assertThat(events()).as("no event for a change of a vanished key").isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_api_key_role WHERE api_key_id = ?", Integer.class,
                loaded.getId())).as("the roles go with the key").isZero();
    }

    @Test
    void theNewestKeyComesFirst() {
        ApiKey older = create(issue(format.generate(RANDOM), "SYN older", Clock.offset(CLOCK, Duration.ofMinutes(-5))));
        ApiKey newer = create(issue(format.generate(RANDOM), "SYN newer", CLOCK));

        assertThat(adapter.findByOwner(owner)).containsExactly(newer, older);
    }

    @Test
    void theLastUseKeepsVersionAndModification() {
        ApiKey stored = create(issue(format.generate(RANDOM), "SYN", CLOCK));
        Instant used = now();

        adapter.recordUse(stored.getId(), used);
        adapter.recordUse(UUID.randomUUID(), used);

        ApiKey loaded = adapter.findById(stored.getId()).orElseThrow();
        assertThat(loaded.getLastUsed()).isEqualTo(used);
        assertThat(loaded.getVersion()).isEqualTo(stored.getVersion());
        assertThat(loaded.getModified()).isEqualTo(stored.getModified());
    }

    @Test
    void theDigestIsUniqueAndDeletingTheProfileDeletesItsKeys() {
        ApiKey stored = create(issue(format.generate(RANDOM), "SYN", CLOCK));
        ApiKey sameDigest = stored.toBuilder().id(UUID.randomUUID()).version(null).build();

        assertThatThrownBy(() -> create(sameDigest)).isInstanceOf(DataIntegrityViolationException.class);
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", owner);

        assertThat(adapter.findById(stored.getId())).isEmpty();
    }
}
