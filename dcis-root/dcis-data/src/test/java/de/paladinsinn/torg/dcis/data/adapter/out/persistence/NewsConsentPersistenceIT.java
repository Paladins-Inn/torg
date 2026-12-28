/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceFilter;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The consent to the naming of an operative, its evidences, and the repetitions of the event in the database (ADR-041).
 * All data is synthetic.
 */
class NewsConsentPersistenceIT extends DcisPersistenceTestSupport {
    private static final Clock CLOCK = Clock.systemUTC();
    private static final OffsetDateTime NOW = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    @Autowired
    private JpaOperativePersistenceAdapter operatives;
    @Autowired
    private JpaNewsConsentEvidenceAdapter evidences;
    @Autowired
    private JpaNewsConsentRepeatAdapter repeats;
    @Autowired
    private PlatformTransactionManager transactionManager;
    private Operative operative;

    @BeforeEach
    void saveOperative() {
        operative = operatives.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().name("Syn Consent "
                + UUID.randomUUID()).build());
    }

    @AfterEach
    void removeOperative() {
        jdbc.update("DELETE FROM dcis_news_consent_evidence WHERE operative_id = ?", operative.getId());
        jdbc.update("DELETE FROM dcis_operative WHERE id = ?", operative.getId());
    }

    private NewsConsentEvidence evidence(final UUID profile, final OffsetDateTime granted) {
        NewsConsentEvidence evidence = NewsConsentEvidence.builder().operative(operative.getId()).profile(profile)
                .granted(granted).declaration("2026-12-28").language("de").handlerName("SYN Handler")
                .handlerEmail("syn@example.invalid").build();
        evidences.add(evidence);
        return evidence;
    }

    private NewsConsentEvidence read(final UUID id) {
        return evidences.find(new NewsConsentEvidenceFilter(operative.getId(), null), new PageRequest(0, 20)).content()
                .stream().filter(found -> found.getId().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void theMarkOfTheOperativeIsStoredAndRemoved() {
        assertThat(operatives.findById(operative.getId()).orElseThrow().hasNewsConsent()).isFalse();
        Operative granted = operatives.save(operative.grantNewsConsent("2026-12-28", CLOCK));
        assertThat(granted.getVersion()).as("receivers recognise the order").isGreaterThan(operative.getVersion());
        assertThat(operatives.findById(operative.getId()).orElseThrow().getNewsConsent().declaration())
                .isEqualTo("2026-12-28");
        operatives.save(granted.endNewsConsent(CLOCK));
        assertThat(operatives.findById(operative.getId()).orElseThrow().hasNewsConsent()).isFalse();
        jdbc.update("UPDATE dcis_operative SET news_consent_since = now() WHERE id = ?", operative.getId());
        assertThat(operatives.findById(operative.getId()).orElseThrow().hasNewsConsent())
                .as("half a consent is none").isFalse();
        assertThat(operatives.save(Operative.newFor(PLAYER_A, CLOCK).toBuilder().id(UUID.randomUUID())
                .name("Syn Consent " + UUID.randomUUID()).build().grantNewsConsent("2026-12-28", CLOCK))
                .hasNewsConsent()).isTrue();
    }

    @Test
    void theEmailAddressIsStoredOnlyEncrypted() {
        NewsConsentEvidence stored = evidence(PLAYER_A, NOW);
        assertThat(jdbc.queryForObject("SELECT handler_email FROM dcis_news_consent_evidence WHERE id = ?", String.class,
                stored.getId())).startsWith("syn:").doesNotContain("example.invalid");
        NewsConsentEvidence read = read(stored.getId());
        assertThat(read.getHandlerEmail()).isEqualTo("syn@example.invalid");
        assertThat(read.getHandlerName()).isEqualTo("SYN Handler");
        assertThat(read.getLanguage()).isEqualTo("de");
        assertThat(read.getGranted()).isEqualTo(NOW);
        assertThat(read.getProfile()).isEqualTo(PLAYER_A);
    }

    @Test
    void theEndClosesTheOpenEvidenceOnly() {
        NewsConsentEvidence first = evidence(PLAYER_A, NOW.minusDays(2));
        assertThat(evidences.end(operative.getId(), NOW.minusDays(1))).isEqualTo(1);
        NewsConsentEvidence second = evidence(PLAYER_A, NOW);
        assertThat(evidences.end(operative.getId(), NOW)).isEqualTo(1);
        assertThat(read(first.getId()).getEnded()).isEqualTo(NOW.minusDays(1));
        assertThat(read(second.getId()).getEnded()).isEqualTo(NOW);
        assertThat(evidences.end(operative.getId(), NOW)).isZero();
        assertThat(evidences.find(new NewsConsentEvidenceFilter(operative.getId(), PLAYER_A), new PageRequest(0, 1)))
                .satisfies(page -> {
                    assertThat(page.totalElements()).isEqualTo(2);
                    assertThat(page.content()).as("the latest first").containsExactly(second);
                });
        assertThat(evidences.find(new NewsConsentEvidenceFilter(null, UUID.randomUUID()), new PageRequest(0, 1))
                .content()).isEmpty();
    }

    @Test
    void aHoldWinsOverTheDeletionAfterTheRetention() {
        UUID purged = UUID.randomUUID();
        UUID id = evidence(purged, NOW).getId();
        UUID other = evidence(PLAYER_A, NOW).getId();
        assertThat(evidences.startRetention(purged, NOW.minusYears(4), NOW.minusSeconds(1))).isEqualTo(1);
        assertThat(evidences.findDue(NOW)).contains(id).doesNotContain(other);
        assertThat(evidences.setHold(id, NOW)).isTrue();
        assertThat(evidences.setHold(id, NOW.plusDays(1))).as("held already").isFalse();
        assertThat(read(id).getHeldSince()).isEqualTo(NOW);
        assertThat(evidences.findDue(NOW)).doesNotContain(id);
        assertThat(evidences.deleteDue(id, NOW)).isFalse();
        assertThat(evidences.setHold(id, null)).isTrue();
        assertThat(evidences.setHold(id, null)).isFalse();
        assertThat(evidences.exists(id)).isTrue();
        assertThat(evidences.deleteDue(id, NOW)).isTrue();
        assertThat(evidences.exists(id)).isFalse();
        assertThat(evidences.deleteDue(other, NOW)).as("the user profile exists").isFalse();
    }

    @Test
    void onlyAnOpenProfileIsLocked() {
        assertThat(evidences.lockOpenProfile(PLAYER_A)).isTrue();
        assertThat(evidences.lockOpenProfile(UUID.randomUUID())).isFalse();
        jdbc.update("UPDATE torg_user_profile SET closed_at = now() WHERE id = ?", PLAYER_A);
        try {
            assertThat(evidences.lockOpenProfile(PLAYER_A)).isFalse();
        } finally {
            jdbc.update("UPDATE torg_user_profile SET closed_at = NULL WHERE id = ?", PLAYER_A);
        }
    }

    @Test
    void ofTwoReplicasOnlyOneTakesARepetition() throws Exception {
        Instant changed = NOW.toInstant();
        Instant due = changed.minus(Duration.ofHours(1));
        repeats.plan(operative.getId(), changed.minus(Duration.ofDays(1)), changed.plus(Duration.ofDays(1)));
        assertThat(repeats.findDue(changed)).doesNotContain(operative.getId());
        repeats.plan(operative.getId(), changed, due);
        assertThat(repeats.findDue(changed)).contains(operative.getId());
        assertThat(repeats.find(operative.getId())).hasValueSatisfying(plan -> {
            assertThat(plan.changed()).isEqualTo(changed);
            assertThat(plan.next()).isEqualTo(due);
        });
        CompletableFuture<Boolean> second = new TransactionTemplate(transactionManager).execute(status -> {
            assertThat(repeats.take(operative.getId(), due, changed.plus(Duration.ofHours(1)))).isTrue();
            CompletableFuture<Boolean> started = CompletableFuture.supplyAsync(
                    () -> repeats.take(operative.getId(), due, changed.plus(Duration.ofHours(1))));
            await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                    "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'", Integer.class) > 0);
            return started;
        });
        assertThat(second.get(30, TimeUnit.SECONDS)).isFalse();
        assertThat(repeats.take(operative.getId(), changed.plus(Duration.ofHours(1)), null)).as("the last one").isTrue();
        assertThat(repeats.find(operative.getId())).isEmpty();
        assertThat(repeats.take(operative.getId(), due, null)).isFalse();
    }

    /** The job takes the last repetition while the handler withdraws the consent: the withdrawal must not fail. */
    @Test
    void aPlanReplacesTheOneThatTheJobTakesAtTheSameMoment() throws Exception {
        Instant changed = NOW.toInstant();
        Instant next = changed.plus(Duration.ofHours(2));
        repeats.plan(operative.getId(), changed.minus(Duration.ofDays(1)), changed);
        CompletableFuture<Void> withdrawal = new TransactionTemplate(transactionManager).execute(status -> {
            assertThat(repeats.take(operative.getId(), changed, null)).isTrue();
            CompletableFuture<Void> started = CompletableFuture.runAsync(
                    () -> repeats.plan(operative.getId(), changed, next));
            await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                    "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'", Integer.class) > 0);
            return started;
        });
        withdrawal.get(30, TimeUnit.SECONDS);
        assertThat(repeats.find(operative.getId())).hasValueSatisfying(
                plan -> assertThat(plan.next()).isEqualTo(next));
    }

    @Test
    void everyConsentIsPlannedAgainAndNoOtherOperative() {
        Instant now = NOW.toInstant();
        assertThat(repeats.planAll(now)).as("without a consent").isZero();
        operative = operatives.save(operative.grantNewsConsent("2026-12-28", CLOCK));
        repeats.plan(operative.getId(), now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(1)));
        for (int call = 0; call < 2; call++) {
            assertThat(repeats.planAll(now)).isEqualTo(1);
            assertThat(repeats.find(operative.getId())).hasValueSatisfying(plan -> {
                assertThat(plan.changed()).isEqualTo(now);
                assertThat(plan.next()).isEqualTo(now);
            });
        }
        jdbc.update("UPDATE dcis_operative SET news_consent_declaration = NULL WHERE id = ?", operative.getId());
        assertThat(repeats.planAll(now)).as("half a consent is none").isZero();
    }

    /** Statements that lock several operatives do it in one order. */
    @Test
    void theOperativesOfAnOwnerComeInTheOrderOfTheirIds() {
        List<UUID> found = operatives.findByOwner(PLAYER_A).stream().map(Operative::getId).toList();
        assertThat(found).contains(operative.getId()).isEqualTo(jdbc.queryForList(
                "SELECT id FROM dcis_operative WHERE owner_profile_id = ? ORDER BY id", UUID.class, PLAYER_A));
    }
}
