/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Deletes the copies of user profiles in the former tables of the DCIS (ADR-064) against PostgreSQL: the copy of a
 * purged profile with its roles and API keys, and the copies of profiles that were purged earlier, but never the copy of
 * a living account. The data is synthetic.
 */
class FormerProfilePersistenceIT extends DcisPersistenceTestSupport {
    private static final Instant NOW = Instant.parse("2030-01-31T10:00:00Z");
    /** Closed exactly three years ago, so the retention has just ended. */
    private static final Instant DUE = Instant.parse("2027-01-31T10:00:00Z");
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Autowired
    private JpaFormerProfileAdapter formerProfiles;
    @Autowired
    private PlatformTransactionManager transactions;

    @AfterEach
    void removeCopies() {
        jdbc.update("DELETE FROM dcis_user_profile WHERE issuer = ?", ISSUER);
    }

    /** Inserts a former profile with the subject {@code sub-<id>}, a role, and an API key with a role. */
    private UUID copy(final Instant closed) {
        UUID id = UUID.randomUUID();
        UUID key = UUID.randomUUID();
        jdbc.update("INSERT INTO dcis_user_profile (id, version, created, deleted, issuer, subject, user_name, name,"
                        + " email) VALUES (?, 0, now(), ?, ?, ?, ?, 'SYN Former', 'v1:local:synthetic')", id,
                closed == null ? null : OffsetDateTime.ofInstant(closed, ZoneOffset.UTC), ISSUER, "sub-" + id,
                "syn-former-" + id);
        jdbc.update("INSERT INTO dcis_user_profile_role (user_profile_id, role) VALUES (?, 'HANDLER')", id);
        jdbc.update("INSERT INTO dcis_api_key (id, version, created, owner_profile_id, prefix, secret_hash,"
                + " description) VALUES (?, 0, now(), ?, 'dcis_syn', ?, 'SYN key')", key, id, key.toString());
        jdbc.update("INSERT INTO dcis_api_key_role (api_key_id, role) VALUES (?, 'HANDLER')", key);
        return id;
    }

    private int copies(final UUID id) {
        return jdbc.queryForObject("SELECT count(*) FROM dcis_user_profile WHERE id = ?", Integer.class, id);
    }

    private int dependents(final UUID id) {
        return jdbc.queryForObject("SELECT (SELECT count(*) FROM dcis_user_profile_role WHERE user_profile_id = ?)"
                + " + (SELECT count(*) FROM dcis_api_key k JOIN dcis_api_key_role r ON r.api_key_id = k.id"
                + " WHERE k.owner_profile_id = ?)", Integer.class, id, id);
    }

    @Test
    void theCopyOfAProfileGoesWithItsRolesAndKeysAndTheOthersStay() {
        UUID purged = copy(null);
        UUID other = copy(null);
        assertThat(dependents(purged)).isEqualTo(2);

        assertThat(formerProfiles.delete(purged)).isOne();
        assertThat(formerProfiles.delete(purged)).as("no copy anymore").isZero();

        assertThat(copies(purged)).isZero();
        assertThat(dependents(purged)).isZero();
        assertThat(copies(other)).isOne();
        assertThat(dependents(other)).isEqualTo(2);
    }

    @Test
    void aCopyWithoutAProfileGoesAfterTheRetentionOnly() {
        UUID due = copy(DUE);
        UUID notYetDue = copy(DUE.plusSeconds(1));
        UUID neverClosed = copy(null);

        assertThat(formerProfiles.deleteExpired(NOW)).isOne();
        assertThat(formerProfiles.deleteExpired(NOW)).as("a second run finds nothing").isZero();

        assertThat(copies(due)).isZero();
        assertThat(copies(notYetDue)).isOne();
        assertThat(copies(neverClosed)).isOne();
    }

    @Test
    void theCopyOfALivingAccountStaysWhateverItSays() {
        // closed before the move, then restored or on hold: the profile with the same id still exists
        UUID restored = copy(DUE.minusSeconds(1));
        profile(restored, "SYN Restored");
        // the same user has a profile with another id
        UUID otherId = copy(DUE.minusSeconds(1));
        UUID living = UUID.randomUUID();
        profile(living, "SYN Living");
        jdbc.update("UPDATE torg_user_profile SET subject = ? WHERE id = ?", "sub-" + otherId, living);

        assertThat(formerProfiles.deleteExpired(NOW)).isZero();
        assertThat(copies(restored)).isOne();
        assertThat(copies(otherId)).isOne();

        // the same subject of another issuer is another user
        jdbc.update("UPDATE torg_user_profile SET issuer = 'https://other.example.invalid' WHERE id = ?", living);
        assertThat(formerProfiles.deleteExpired(NOW)).isOne();
        assertThat(copies(otherId)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"dcis_user_profile", "torg_user_profile"})
    void aMissingTableDeletesNothing(final String table) {
        UUID due = copy(DUE);

        new TransactionTemplate(transactions).executeWithoutResult(transaction -> {
            transaction.setRollbackOnly();
            jdbc.execute("ALTER TABLE " + table + " RENAME TO syn_dropped");
            assertThat(formerProfiles.deleteExpired(NOW)).isZero();
            if (table.startsWith("dcis")) {
                assertThat(formerProfiles.delete(due)).isZero();
            }
        });

        assertThat(copies(due)).isOne();
    }
}
