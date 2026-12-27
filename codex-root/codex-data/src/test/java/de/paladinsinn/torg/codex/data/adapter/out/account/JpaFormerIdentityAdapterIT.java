/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.account;

import de.paladinsinn.torg.codex.data.CodexDataPersistenceTestSupport;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Deletes the former editorial identities of purged user profiles (ADR-064) against PostgreSQL, but never the identity
 * of a living account. The tables of {@code torg-security} are not part of the schema of this module, so a test creates
 * the columns that the adapter reads. Every test runs in a transaction that is rolled back afterwards, its tables
 * included. The data is synthetic.
 */
@Transactional
class JpaFormerIdentityAdapterIT extends CodexDataPersistenceTestSupport {
    private static final Instant NOW = Instant.parse("2030-01-31T10:00:00Z");
    private static final String ISSUER = "https://issuer.test";

    @Autowired
    private JpaFormerIdentityAdapter identities;

    @PersistenceContext
    private EntityManager entities;

    private void sql(final String statement) {
        entities.createNativeQuery(statement).executeUpdate();
    }

    private void createProfiles() {
        sql("CREATE TABLE torg_user_profile (id uuid PRIMARY KEY, issuer text NOT NULL, subject text NOT NULL)");
    }

    private void profile(final UUID id, final String subject) {
        sql("INSERT INTO torg_user_profile (id, issuer, subject) VALUES ('" + id + "', '" + ISSUER + "', '" + subject
                + "')");
    }

    /** Inserts an identity with the subject {@code syn-<id>}. */
    private UUID identity(final Instant purgeAfter, final boolean hold) {
        UUID id = UUID.randomUUID();
        String purge = purgeAfter == null ? "NULL, NULL" : "now(), '" + purgeAfter + "'";
        sql("INSERT INTO torg_editorial_identity (id, issuer, subject, display_name, closed_at, purge_after,"
                + " retention_hold) VALUES ('" + id + "', '" + ISSUER + "', 'syn-" + id + "', 'SYN " + id + "', "
                + purge + ", " + hold + ")");
        return id;
    }

    private boolean exists(final UUID id) {
        return (Boolean) entities.createNativeQuery("SELECT EXISTS (SELECT 1 FROM torg_editorial_identity"
                + " WHERE id = :id)", Boolean.class).setParameter("id", id).getSingleResult();
    }

    @Test
    void theIdentityOfAProfileGoesAndTheOthersStay() {
        UUID purged = identity(null, false);
        UUID other = identity(null, false);

        assertThat(identities.delete(purged)).isOne();
        assertThat(identities.delete(purged)).as("no identity anymore").isZero();

        assertThat(exists(purged)).isFalse();
        assertThat(exists(other)).isTrue();
    }

    @Test
    void anIdentityWithoutAProfileGoesOnlyIfItsAccountIsPastTheRetention() {
        createProfiles();
        UUID due = identity(NOW, false);
        UUID notYetDue = identity(NOW.plusSeconds(1), false);
        UUID held = identity(NOW.minusSeconds(1), true);
        UUID neverClosed = identity(null, false);

        assertThat(identities.deleteExpired(NOW)).isOne();
        assertThat(identities.deleteExpired(NOW)).as("a second run finds nothing").isZero();

        assertThat(exists(due)).isFalse();
        assertThat(exists(notYetDue)).isTrue();
        assertThat(exists(held)).isTrue();
        assertThat(exists(neverClosed)).as("an identity that an old instance created after the move").isTrue();
    }

    @Test
    void theIdentityOfALivingAccountStaysWhateverItSays() {
        createProfiles();
        UUID restored = identity(NOW.minusSeconds(1), false);
        profile(restored, "syn-" + restored);
        UUID otherId = identity(NOW.minusSeconds(1), false);
        UUID living = UUID.randomUUID();
        profile(living, "syn-" + otherId);

        assertThat(identities.deleteExpired(NOW)).isZero();
        assertThat(exists(restored)).isTrue();
        assertThat(exists(otherId)).isTrue();

        // the same subject of another issuer is another user
        sql("UPDATE torg_user_profile SET issuer = 'https://other.test' WHERE id = '" + living + "'");
        assertThat(identities.deleteExpired(NOW)).isOne();
        assertThat(exists(otherId)).isFalse();
    }

    @Test
    void aMissingTableDeletesNothing() {
        UUID due = identity(NOW, false);
        assertThat(identities.deleteExpired(NOW)).as("without the user profiles, nothing is proved").isZero();
        assertThat(exists(due)).isTrue();

        sql("ALTER TABLE torg_editorial_identity RENAME TO syn_dropped");
        assertThat(identities.deleteExpired(NOW)).isZero();
        assertThat(identities.delete(due)).isZero();
    }
}
