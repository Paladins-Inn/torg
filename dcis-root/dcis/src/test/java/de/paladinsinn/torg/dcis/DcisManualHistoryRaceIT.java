/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/**
 * A manual history entry of the owner at the moment of the deletion of the operative or of the purge of the profile
 * (ADR-041, ADR-053) on PostgreSQL: whichever comes first, the text of the entry does not outlive the erasure. All data
 * is synthetic.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisManualHistoryRaceIT {
    private static final Clock CLOCK = Clock.systemUTC();
    private static final String FACTION = "delphi-council";
    private static final String TYPED = "Typed at the same moment";

    @Autowired
    private OperativeCommand operatives;
    @Autowired
    private AccountLifecycle accounts;
    @Autowired
    private UserProfilePersistencePort profiles;
    @Autowired
    private de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort sharedProfiles;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private OperativeCaller owner;
    private Operative operative;

    @BeforeEach
    void createOperative() {
        String unique = "race-" + UUID.randomUUID();
        UserProfile profile = SharedTestProfiles.store(sharedProfiles, profiles, UserProfile.newFor(
                "https://sso.example.invalid/realms/syn", "sub-" + unique, "u-" + unique, "SYN race", null,
                Set.of(UserRole.HANDLER), CLOCK));
        owner = new OperativeCaller(profile.getUserName(), Set.of("HANDLER"), profile.getId());
        operative = operatives.save(FACTION, Operative.newFor(FACTION, profile.getId(), CLOCK).toBuilder()
                .name("Syn-" + UUID.randomUUID().toString().substring(0, 8)).description("Synthetic").build(), null,
                owner);
    }

    @AfterEach
    void removeTestData() {
        // The entry of the deletion follows in a thread of its own, because the test surrounds the use case (ADR-053).
        await().atMost(Duration.ofSeconds(30)).until(() -> entries("Deleted operative") > 0);
        jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", operative.getId());
        jdbc.update("DELETE FROM dcis_operative WHERE id = ?", operative.getId());
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", owner.profileId());
    }

    private void addEntry() {
        operatives.addHistory(operative, HistoryType.PUBLIC, TYPED, owner);
    }

    private void delete() {
        operatives.pseudonymize(FACTION, operative.getId(), owner);
    }

    private void purge() {
        assertThat(accounts.purge(owner.profileId())).isTrue();
    }

    private void closeLongAgo() {
        jdbc.update("UPDATE torg_user_profile SET closed_at = now() - interval '4 years',"
                + " purge_after = now() - interval '1 year' WHERE id = ?", owner.profileId());
    }

    /** Runs the first step, starts the second one before the commit, and waits until it is blocked. */
    private CompletableFuture<Void> race(final Runnable first, final Runnable second) {
        return new TransactionTemplate(transactionManager).execute(status -> {
            first.run();
            CompletableFuture<Void> started = CompletableFuture.runAsync(second);
            await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                    "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'", Integer.class) > 0);
            return started;
        });
    }

    private int entries(final String text) {
        return jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_id = ? AND data = ?", Integer.class,
                operative.getId(), text);
    }

    private static void assertRefused(final CompletableFuture<Void> entry) {
        assertThatThrownBy(() -> entry.get(30, TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(OperativePseudonymizedException.class);
    }

    @Test
    void anEntryAfterARunningDeletionIsRefused() {
        assertRefused(race(this::delete, this::addEntry));

        assertThat(entries(TYPED)).isZero();
    }

    @Test
    void aDeletionAfterARunningEntryErasesItsText() throws Exception {
        race(this::addEntry, this::delete).get(30, TimeUnit.SECONDS);

        assertThat(entries(TYPED)).isZero();
        assertThat(entries(HistoryEntry.ERASED_DATA)).isOne();
    }

    @Test
    void anEntryAfterARunningPurgeIsRefused() {
        closeLongAgo();

        assertRefused(race(this::purge, this::addEntry));

        assertThat(entries(TYPED)).isZero();
    }

    @Test
    void aPurgeAfterARunningEntryRewritesIt() throws Exception {
        closeLongAgo();

        race(this::addEntry, this::purge).get(30, TimeUnit.SECONDS);

        assertThat(entries(TYPED)).isZero();
        assertThat(entries(HistoryEntry.PSEUDONYMIZED_DATA)).isPositive();
    }
}
