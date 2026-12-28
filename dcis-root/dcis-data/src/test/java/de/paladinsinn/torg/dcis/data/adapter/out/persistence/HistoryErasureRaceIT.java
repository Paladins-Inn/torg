/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.service.HistoryRecorder;
import de.paladinsinn.torg.dcis.application.service.PendingHistory;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/**
 * A late history entry and an erasure in two real transactions (ADR-041, ADR-053, ADR-064): whoever comes first, the typed
 * text and the purged creator are gone in the end. The entry itself stays, also if the database refuses its text.
 */
class HistoryErasureRaceIT extends DcisPersistenceTestSupport {
    private static final Clock CLOCK = Clock.systemUTC();
    private static final String TYPED = "Renamed from Old Name";
    private static final String DEFAULT = "default text";

    @Autowired
    private JpaOperativePersistenceAdapter operatives;
    @Autowired
    private JpaHistoryPersistenceAdapter history;
    @Autowired
    private JpaProfileReferenceAdapter references;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactions;
    private HistoryRecorder recorder;
    private Operative saved;
    private UUID creator;

    @BeforeEach
    void saveOperative() {
        transactions = new TransactionTemplate(transactionManager);
        recorder = new HistoryRecorder(history, entry -> entry, (key, arguments) -> DEFAULT, CLOCK);
        creator = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name, name,"
                + " time_zone, publicly_visible, retention_hold) SELECT ?, 0, created, modified, issuer, ?, ?, 'Syn Race',"
                + " time_zone, FALSE, FALSE FROM torg_user_profile WHERE id = ?", creator, "sub-" + creator,
                "syn-" + creator, PLAYER_A);
        saved = operatives.save(Operative.newFor(creator, CLOCK).toBuilder().name("Syn Race " + creator)
                .description("Synthetic").build());
    }

    @AfterEach
    void removeOperative() {
        jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", saved.getId());
        jdbc.update("DELETE FROM dcis_operative WHERE id = ?", saved.getId());
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", creator);
    }

    private PendingHistory pending(final String text) {
        return recorder.record(new OperativeEvent(DcisChange.UPDATED, saved, EventHistory.of(creator, text,
                EventHistoryEntry.of(HistoryOwnerType.OPERATIVE, saved.getId(), HistoryType.PUBLIC, "syn", true))));
    }

    private void store(final PendingHistory entries) {
        transactions.executeWithoutResult(status -> entries.store(entries.occurredAt()));
    }

    /** The deletion as its use case does it: first the data of the operative, then the typed texts. */
    private void delete() {
        transactions.executeWithoutResult(status -> {
            operatives.save(saved.pseudonymize(CLOCK));
            List<UUID> typed = history.findByCreator(HistoryOwnerType.OPERATIVE, saved.getId(), creator).stream()
                    .filter(entry -> TYPED.equals(entry.getData())).map(HistoryEntry::getId).toList();
            if (!typed.isEmpty()) {
                history.replaceTexts(typed, HistoryEntry.ERASED_DATA, OffsetDateTime.now(CLOCK));
            }
        });
    }

    private void awaitBlockedStatement() {
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'", Integer.class) > 0);
    }

    /** Runs the first step, starts the second one before the commit, and waits until it is blocked. */
    private void race(final Runnable first, final Runnable second) throws Exception {
        CompletableFuture<Void> blocked = transactions.execute(status -> {
            first.run();
            CompletableFuture<Void> started = CompletableFuture.runAsync(second);
            awaitBlockedStatement();
            return started;
        });
        blocked.get(30, TimeUnit.SECONDS);
    }

    private List<String> texts() {
        return jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ?", String.class, saved.getId());
    }

    @Test
    void anEntryAfterARunningDeletionKeepsNoTypedText() throws Exception {
        PendingHistory late = pending(TYPED);

        race(this::delete, () -> store(late));

        assertThat(texts()).containsExactly(DEFAULT);
    }

    @Test
    void aDeletionAfterARunningEntryErasesItsText() throws Exception {
        PendingHistory late = pending(TYPED);

        race(() -> store(late), this::delete);

        assertThat(texts()).containsExactly(HistoryEntry.ERASED_DATA);
    }

    @Test
    void withoutADeletionTheTypedTextStays() {
        store(pending(TYPED));

        assertThat(texts()).containsExactly(TYPED);
        assertThat(history.lockErasedOperative(saved.getId(), saved.getVersion())).isFalse();
        assertThat(history.lockErasedOperative(saved.getId(), null)).as("another version, not deleted").isFalse();
        assertThat(history.lockErasedOperative(UUID.randomUUID(), 1)).as("an unknown operative").isFalse();
        delete();
        assertThat(history.lockErasedOperative(saved.getId(), saved.getVersion()))
                .as("the condition of the domain").isTrue()
                .isEqualTo(operatives.findById(saved.getId()).orElseThrow().isPseudonymized());
    }

    /** The purge as its use case does it: it locks the profile, releases every reference, and deletes the profile. */
    private void purge() {
        transactions.executeWithoutResult(status -> {
            jdbc.queryForList("SELECT id FROM torg_user_profile WHERE id = ? FOR UPDATE", UUID.class, creator);
            operatives.save(saved.releaseToOrganisation(CLOCK));
            references.release(creator, HistoryEntry.PSEUDONYMIZED_DATA, OffsetDateTime.now(CLOCK));
            jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", creator);
        });
    }

    @Test
    void anEntryAfterARunningPurgeNamesNobody() throws Exception {
        PendingHistory late = pending(TYPED);

        race(this::purge, () -> store(late));

        assertThat(texts()).containsExactly(DEFAULT);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_id = ? AND creator_profile_id"
                + " IS NULL", Integer.class, saved.getId())).isOne();
        assertThat(history.lockProfiles(Set.of(creator, PLAYER_A))).containsExactly(creator);
    }

    @Test
    void aPurgeAfterARunningEntryRewritesIt() throws Exception {
        PendingHistory late = pending(TYPED);

        race(() -> store(late), this::purge);

        assertThat(texts()).containsExactly(HistoryEntry.PSEUDONYMIZED_DATA);
    }

    @Test
    void aTextThatTheDatabaseRefusesDoesNotCostTheEntry() {
        for (String refused : List.of("a\u0000b", "x".repeat(HistoryEntry.MAX_DATA_LENGTH + 1))) {
            PendingHistory entries = pending(refused);
            assertThatThrownBy(() -> store(entries)).as("a data error, which no repetition cures")
                    .isInstanceOf(DataIntegrityViolationException.class);

            assertThat(entries.dropUserText()).hasSize(1);
            store(entries);
        }

        assertThat(texts()).containsExactly(DEFAULT, DEFAULT);
    }
}
