/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.codex.web.admin.EditorialTestSupport;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.autoconfigure.TorgSecurityProperties;
import de.paladinsinn.torg.core.security.purge.ProfilePurgeJob;
import de.paladinsinn.torg.core.security.purge.ProfilePurgeSchedule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The purge of a user profile in the running Torg Codex (ADR-064) on PostgreSQL: the former editorial identity goes in
 * the transaction of the purge. {@link ProfileAccountJobsIT} runs the scheduled job. All data is synthetic.
 */
class FormerIdentityPurgeIT extends EditorialTestSupport {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn-former";

    @Autowired
    private AccountLifecycle lifecycle;
    @Autowired
    private ProfilePurgeJob job;
    @Autowired
    private ObjectProvider<ProfilePurgeSchedule> schedule;
    @Autowired
    private TorgSecurityProperties security;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactions;

    @AfterEach
    void removeData() {
        jdbc.update("DELETE FROM torg_user_profile WHERE issuer = ?", ISSUER);
        jdbc.update("DELETE FROM torg_editorial_identity WHERE issuer = ?", ISSUER);
    }

    private int rows(final String table, final UUID id) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE id = ?", Integer.class, id);
    }

    @Test
    void theFormerIdentityGoesInTheTransactionOfThePurge() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name,"
                + " closed_at, purge_after) VALUES (?, 0, now(), now(), ?, ?, ?, now() - interval '4 years',"
                + " now() - interval '1 year')", id, ISSUER, "sub-" + id, "syn-former-" + id);
        jdbc.update("INSERT INTO torg_editorial_identity (id, issuer, subject, display_name) VALUES (?, ?, ?, ?)", id,
                ISSUER, "sub-" + id, "SYN Former " + id);

        new TransactionTemplate(transactions).executeWithoutResult(transaction -> {
            transaction.setRollbackOnly();
            assertThat(lifecycle.purge(id)).isTrue();
        });
        assertThat(rows("torg_user_profile", id)).as("a failed purge keeps both").isOne();
        assertThat(rows("torg_editorial_identity", id)).isOne();

        assertThat(lifecycle.purge(id)).isTrue();
        assertThat(rows("torg_user_profile", id)).isZero();
        assertThat(rows("torg_editorial_identity", id)).isZero();
    }

    @Test
    void theJobOfTheApplicationPurgesTheProfileAndTheIdentitiesOfEarlierPurges() {
        UUID due = UUID.randomUUID();
        UUID orphan = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name,"
                + " closed_at, purge_after) VALUES (?, 0, now(), now(), ?, ?, ?, now() - interval '4 years',"
                + " now() - interval '1 year')", due, ISSUER, "sub-" + due, "syn-former-" + due);
        jdbc.update("INSERT INTO torg_editorial_identity (id, issuer, subject, display_name, closed_at, purge_after)"
                + " VALUES (?, ?, ?, ?, now() - interval '4 years', now() - interval '1 year')", orphan, ISSUER,
                "sub-" + orphan, "SYN Former " + orphan);

        assertThat(job.purge().purged()).isOne();

        assertThat(rows("torg_user_profile", due)).isZero();
        assertThat(rows("torg_editorial_identity", orphan)).isZero();
    }

    @Test
    void thePropertiesOfTheTorgCodexSwitchAndPlanTheSharedSchedule() {
        assertThat(schedule.getIfAvailable()).isNull();
        assertThat(security.getProfilePurge().getCron()).isEqualTo("0 30 3 * * *");
    }
}
