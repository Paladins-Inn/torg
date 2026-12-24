/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.data.CampaignTestData;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.domain.model.ApiKey;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyDigest;
import de.paladinsinn.torg.dcis.domain.model.ApiKeySecret;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The persistence of the API keys against PostgreSQL (ADR-061): the mapping validates against the schema changeset,
 * the table holds only prefix and hash, the history entry commits with the change, the last use changes neither the
 * version nor the time of the last change, and deleting the profile deletes its keys. All data is synthetic.
 */
class ApiKeyPersistenceIT extends DcisPersistenceTestSupport {
    private static final Clock CLOCK = Clock.systemUTC();
    private static final UUID OWNER = CampaignTestData.PLAYER_A;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ApiKeyDigest SHA = ApiKeyDigest.sha256();
    /** A keyed digest with a fixed value: the test checks the storage, not the digest. */
    private static final ApiKeyDigest KEYED = new ApiKeyDigest() {
        @Override
        public Digest digest(final ApiKeySecret secret) {
            return new Digest("syn-key", "1".repeat(64));
        }

        @Override
        public boolean matches(final ApiKeySecret secret, final String keyId, final String stored) {
            return "syn-key".equals(keyId) && "1".repeat(64).equals(stored);
        }
    };

    @Autowired
    private JpaApiKeyPersistenceAdapter adapter;
    @Autowired
    private JpaUserProfilePersistenceAdapter profiles;

    @BeforeEach
    void cleanUpKeys() {
        jdbc.update("DELETE FROM dcis_api_key");
    }

    /** A key without a role and without expiry, with a plain SHA-256 hash. */
    private static ApiKey plain(final UUID owner, final String description, final Clock clock) {
        return ApiKey.issue(owner, ApiKeySecret.generate(RANDOM), SHA, description, Set.of(), null, clock);
    }

    private static HistoryEntry entry(final String text) {
        return HistoryEntry.of(HistoryOwnerType.USER_PROFILE, OWNER, OWNER, HistoryType.PRIVATE, text, CLOCK);
    }

    @Test
    void aKeyRoundTripsWithoutItsSecret() {
        ApiKeySecret secret = ApiKeySecret.generate(RANDOM);
        OffsetDateTime expires = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).truncatedTo(ChronoUnit.MILLIS);

        ApiKey stored = adapter.create(ApiKey.issue(OWNER, secret, KEYED, "SYN build server",
                Set.of(UserRole.HANDLER, UserRole.JUDGE), expires, CLOCK),
                entry("Created API key " + secret.prefix()));

        ApiKey loaded = adapter.findById(stored.getId()).orElseThrow();
        assertThat(loaded.getVersion()).isNotNull();
        assertThat(loaded.getOwnerProfileId()).isEqualTo(OWNER);
        assertThat(loaded.getPrefix()).isEqualTo(secret.prefix());
        assertThat(loaded.getSecretHash()).isEqualTo("1".repeat(64));
        assertThat(loaded.getDigestKeyId()).isEqualTo("syn-key");
        assertThat(loaded.getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.JUDGE);
        assertThat(loaded.getRateLimit()).isEqualTo(ApiKey.UNLIMITED);
        assertThat(loaded.getDescription()).isEqualTo("SYN build server");
        assertThat(loaded.getExpires()).isEqualTo(expires);
        assertThat(loaded.getLastUsed()).isNull();
        assertThat(loaded.matches(secret, KEYED)).isTrue();
        assertThat(adapter.findByPrefix(secret.prefix())).containsExactly(loaded);
        assertThat(adapter.findByOwner(OWNER)).containsExactly(loaded);
        assertThat(adapter.findByOwner(CampaignTestData.PLAYER_B)).isEmpty();
        // The table never holds the secret.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_api_key WHERE secret_hash = ? OR prefix = ?"
                + " OR description = ?", Integer.class, secret.value(), secret.value(), secret.value())).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_type = 'USER_PROFILE'"
                + " AND owner_id = ? AND type = 'PRIVATE'", Integer.class, OWNER)).isEqualTo(1);
    }

    @Test
    void aChangeStoresDescriptionRolesExpiryAndRateLimitAndKeepsTheRest() {
        ApiKey created = adapter.create(ApiKey.issue(OWNER, ApiKeySecret.generate(RANDOM), SHA, "SYN",
                Set.of(UserRole.HANDLER), null, CLOCK), entry("Created"));
        ApiKey stored = adapter.findById(created.getId()).orElseThrow();
        OffsetDateTime expires = OffsetDateTime.now(ZoneOffset.UTC).plusDays(9).truncatedTo(ChronoUnit.MILLIS);

        ApiKey changed = adapter.update(stored.withDetails("SYN changed", Set.of(UserRole.COMMANDER, UserRole.ORGA),
                expires, CLOCK).withRateLimit(42, CLOCK), entry("Changed")).orElseThrow();

        ApiKey loaded = adapter.findById(created.getId()).orElseThrow();
        assertThat(loaded).isEqualTo(changed);
        assertThat(loaded.getDescription()).isEqualTo("SYN changed");
        assertThat(loaded.getRoles()).containsExactlyInAnyOrder(UserRole.COMMANDER, UserRole.ORGA);
        assertThat(loaded.getExpires()).isEqualTo(expires);
        assertThat(loaded.getRateLimit()).isEqualTo(42);
        assertThat(loaded.getSecretHash()).isEqualTo(stored.getSecretHash());
        assertThat(loaded.getDigestKeyId()).isNull();
        assertThat(loaded.getPrefix()).isEqualTo(stored.getPrefix());
        assertThat(loaded.getVersion()).isGreaterThan(stored.getVersion());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_id = ?", Integer.class, OWNER))
                .isEqualTo(2);

        adapter.delete(loaded, entry("Revoked"));
        assertThat(adapter.update(loaded, entry("Changed again"))).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_api_key_role WHERE api_key_id = ?", Integer.class,
                loaded.getId())).as("the roles go with the key").isZero();
    }

    @Test
    void theNewestKeyComesFirst() {
        ApiKey older = adapter.create(plain(OWNER, "SYN older",
                Clock.offset(CLOCK, java.time.Duration.ofMinutes(-5))), entry("Created older"));
        ApiKey newer = adapter.create(plain(OWNER, "SYN newer", CLOCK),
                entry("Created newer"));

        assertThat(adapter.findByOwner(OWNER)).containsExactly(newer, older);
    }

    @Test
    void theLastUseKeepsVersionAndModification() {
        ApiKey created = adapter.create(plain(OWNER, "SYN", CLOCK),
                entry("Created"));
        // Read back: the database stores microseconds, the entity carried nanoseconds.
        ApiKey stored = adapter.findById(created.getId()).orElseThrow();
        OffsetDateTime used = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);

        adapter.recordUse(stored.getId(), used);
        adapter.recordUse(UUID.randomUUID(), used);

        ApiKey loaded = adapter.findById(stored.getId()).orElseThrow();
        assertThat(loaded.getLastUsed()).isEqualTo(used);
        assertThat(loaded.getVersion()).isEqualTo(stored.getVersion());
        assertThat(loaded.getModified()).isEqualTo(stored.getModified());
    }

    @Test
    void revokingDeletesTheKeyAndWritesTheEntry() {
        ApiKey stored = adapter.create(plain(OWNER, "SYN", CLOCK),
                entry("Created"));

        adapter.delete(stored, entry("Revoked"));

        assertThat(adapter.findById(stored.getId())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_id = ?", Integer.class, OWNER))
                .isEqualTo(2);
    }

    @Test
    void deletingTheProfileDeletesItsKeys() {
        UUID profile = UUID.randomUUID();
        profile(profile, "SYN Short-lived");
        ApiKey stored = adapter.create(plain(profile, "SYN", CLOCK),
                HistoryEntry.of(HistoryOwnerType.USER_PROFILE, profile, profile, HistoryType.PRIVATE, "Created",
                        CLOCK));

        jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", profile);
        jdbc.update("DELETE FROM dcis_user_profile WHERE id = ?", profile);

        assertThat(adapter.findById(stored.getId())).isEmpty();
    }

    @Test
    void theRoleCheckIsRecordedWithoutChangingTheProfileAndSurvivesASave() {
        var before = profiles.findById(OWNER).orElseThrow();
        assertThat(before.getRolesVerified()).isNull();
        OffsetDateTime verified = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);

        profiles.recordRolesVerified(OWNER, verified);

        var after = profiles.findById(OWNER).orElseThrow();
        assertThat(after.getRolesVerified()).isEqualTo(verified);
        assertThat(after.getVersion()).isEqualTo(before.getVersion());
        // A later change of the profile keeps the time of the check.
        var saved = profiles.save(after.withDetails("SYN Renamed", false, java.util.Set.of(), CLOCK),
                HistoryEntry.of(HistoryOwnerType.USER_PROFILE, OWNER, OWNER, HistoryType.PUBLIC, "Modified", CLOCK));
        assertThat(saved.getRolesVerified()).isEqualTo(verified);
    }
}
