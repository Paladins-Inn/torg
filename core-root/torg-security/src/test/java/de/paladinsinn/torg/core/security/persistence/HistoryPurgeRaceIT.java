/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.application.service.ProfileHistoryRecorder;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * A late entry and the purge of a profile in two real transactions (ADR-053, ADR-064): the entry waits for the purge and
 * brings nothing of the profile back, and the purge waits for the entry and deletes it.
 */
class HistoryPurgeRaceIT extends SecurityPersistenceTestSupport {
    @Autowired
    private ProfileHistoryPersistencePort history;
    @Autowired
    private UserProfilePersistencePort profiles;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactions;
    private UUID purged;
    private UUID other;

    @BeforeEach
    void createProfiles() {
        transactions = new TransactionTemplate(transactionManager);
        purged = profiles.save(newProfile("syn-purged")).getId();
        other = profiles.save(newProfile("syn-other")).getId();
    }

    private void storeLater(final UUID profile, final UUID creator) {
        ProfileHistoryEvent entry = new ProfileHistoryEvent(UUID.randomUUID(), profile, creator,
                ProfileHistoryType.LOCKED, null, now());
        transactions.executeWithoutResult(status -> new ProfileHistoryRecorder(history, UUID::randomUUID).store(entry,
                now()));
    }

    private void awaitBlockedStatement() {
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'", Integer.class) > 0);
    }

    private List<ProfileHistoryEvent> entries(final UUID profile) {
        return history.findByProfile(profile, new PageRequest(0, 10)).content();
    }

    @Test
    void anEntryThatIsWrittenDuringThePurgeNamesNobodyAndRevivesNothing() throws Exception {
        List<CompletableFuture<Void>> late = transactions.execute(status -> {
            profiles.delete(purged);
            List<CompletableFuture<Void>> writers = List.of(
                    CompletableFuture.runAsync(() -> storeLater(purged, purged)),
                    CompletableFuture.runAsync(() -> storeLater(other, purged)));
            awaitBlockedStatement();
            return writers;
        });
        for (CompletableFuture<Void> writer : late) {
            writer.get(30, TimeUnit.SECONDS);
        }

        assertThat(entries(purged)).isEmpty();
        assertThat(entries(other)).singleElement().satisfies(
                entry -> assertThat(entry.creatorProfileId()).isNull());
    }

    @Test
    void thePurgeWaitsForAnEntryAndDeletesIt() throws Exception {
        CompletableFuture<Void> purge = transactions.execute(status -> {
            storeLater(purged, other);
            CompletableFuture<Void> deletion = CompletableFuture.runAsync(() -> profiles.delete(purged));
            awaitBlockedStatement();
            return deletion;
        });
        purge.get(30, TimeUnit.SECONDS);

        assertThat(entries(purged)).isEmpty();
        assertThat(profiles.findById(purged)).isEmpty();
    }
}
