/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.data.CampaignTestData;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaFactionPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaOperativePersistenceAdapter;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Optimistic locking of operatives and factions against PostgreSQL with two transactions (to-do 37): an object read
 * before another transaction changed it does not overwrite that change, neither when it is saved later nor when the
 * other transaction commits between the read and the save of the same transaction. All data is synthetic.
 */
class OptimisticLockingIT extends DcisPersistenceTestSupport {
    private static final Clock CLOCK = Clock.systemUTC();

    @Autowired
    private JpaOperativePersistenceAdapter operatives;
    @Autowired
    private JpaFactionPersistenceAdapter factions;
    @Autowired
    private PlatformTransactionManager transactions;

    private TransactionTemplate outer;
    private TransactionTemplate other;

    @BeforeEach
    void setUpTransactions() {
        outer = new TransactionTemplate(transactions);
        other = new TransactionTemplate(transactions);
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    private static HistoryEntry entry(final HistoryOwnerType type, final UUID id) {
        return HistoryEntry.of(type, id, CampaignTestData.ORGA, HistoryType.PUBLIC, "Modified", CLOCK);
    }

    private Operative storedOperative() {
        Operative operative = Operative.newFor(CampaignTestData.PLAYER_A, CLOCK).toBuilder()
                .name("Syn Lock " + UUID.randomUUID().toString().substring(0, 8)).build();
        return operatives.save(operative, entry(HistoryOwnerType.OPERATIVE, operative.getId()));
    }

    private Faction storedFaction() {
        Faction faction = Faction.newFor("syn-lock", "SYN Lock", null, Faction.DEFAULT_COSM,
                Faction.DEFAULT_COSM_ID, null, CLOCK);
        return factions.save(faction, entry(HistoryOwnerType.FACTION, faction.getId()));
    }

    @Test
    void anOperativeReadBeforeTheChangeOfAnotherUserIsRefusedLater() {
        Operative stored = storedOperative();
        Operative first = operatives.findById(stored.getId()).orElseThrow();
        Operative second = operatives.findById(stored.getId()).orElseThrow();

        Operative changed = operatives.save(first.toBuilder().occupation("Syn first").build(),
                entry(HistoryOwnerType.OPERATIVE, stored.getId()));

        assertThat(changed.getVersion()).isGreaterThan(stored.getVersion());
        assertThatThrownBy(() -> operatives.save(second.toBuilder().occupation("Syn second").build(),
                entry(HistoryOwnerType.OPERATIVE, stored.getId()))).isInstanceOf(ConcurrentChangeException.class);
        assertThat(operatives.findById(stored.getId()).orElseThrow().getOccupation()).isEqualTo("Syn first");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_id = ?", Integer.class,
                stored.getId())).as("the refused change writes no entry").isEqualTo(2);
    }

    @Test
    void anOperativeChangedByAnotherTransactionBetweenReadAndSaveIsRefused() {
        Operative stored = storedOperative();

        assertThatThrownBy(() -> outer.executeWithoutResult(status -> {
            Operative read = operatives.findById(stored.getId()).orElseThrow();
            other.executeWithoutResult(inner -> operatives.save(
                    operatives.findById(stored.getId()).orElseThrow().pseudonymize(CLOCK),
                    entry(HistoryOwnerType.OPERATIVE, stored.getId())));
            operatives.save(read.toBuilder().occupation("Syn stale").build(),
                    entry(HistoryOwnerType.OPERATIVE, stored.getId()));
        })).isInstanceOf(ConcurrentChangeException.class);

        Operative loaded = operatives.findById(stored.getId()).orElseThrow();
        assertThat(loaded.isFrozen()).as("the pseudonymization of the other transaction stays").isTrue();
        assertThat(loaded.getOccupation()).isNull();
    }

    @Test
    void aFactionReadBeforeTheChangeOfAnotherUserIsRefusedLater() {
        Faction stored = storedFaction();
        Faction second = factions.findById(stored.getId()).orElseThrow();

        factions.save(stored.withDetails("SYN First", null, null, CLOCK), entry(HistoryOwnerType.FACTION,
                stored.getId()));

        assertThatThrownBy(() -> factions.save(second.withDetails("SYN Second", null, null, CLOCK),
                entry(HistoryOwnerType.FACTION, stored.getId()))).isInstanceOf(ConcurrentChangeException.class);
        assertThat(factions.findById(stored.getId()).orElseThrow().getName()).isEqualTo("SYN First");
    }

    @Test
    void aFactionChangedByAnotherTransactionBetweenReadAndSaveIsRefused() {
        Faction stored = storedFaction();

        assertThatThrownBy(() -> outer.executeWithoutResult(status -> {
            Faction read = factions.findById(stored.getId()).orElseThrow();
            other.executeWithoutResult(inner -> factions.save(
                    factions.findById(stored.getId()).orElseThrow().withDetails("SYN Other", null, null, CLOCK),
                    entry(HistoryOwnerType.FACTION, stored.getId())));
            factions.save(read.withDetails("SYN Stale", null, null, CLOCK),
                    entry(HistoryOwnerType.FACTION, stored.getId()));
        })).isInstanceOf(ConcurrentChangeException.class);

        assertThat(factions.findById(stored.getId()).orElseThrow().getName()).isEqualTo("SYN Other");
    }
}
