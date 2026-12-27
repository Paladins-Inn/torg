/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER_2;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_B;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_C;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Round-trips arbitrations with their parties and blocklists through the persistence adapter against PostgreSQL and
 * checks every query of the port (ADR-060): the status boundaries, the viewer restriction, the order, and the last
 * judge assignment over all arbitrations. The data is synthetic.
 */
class ArbitrationPersistenceIT extends DcisPersistenceTestSupport {
    private static final PageRequest FIRST_PAGE = new PageRequest(0, 20);
    private static final ArbitrationFilter EVERYTHING = new ArbitrationFilter(true, true);

    @Autowired
    private JpaArbitrationPersistenceAdapter arbitrations;

    @Autowired
    private JpaHistoryPersistenceAdapter history;

    @Autowired
    private PlatformTransactionManager transactions;

    /** The arbitrations refer to user profiles, which the base class deletes before every test. */
    @AfterEach
    void deleteArbitrations() {
        jdbc.update("DELETE FROM dcis_arbitration");
    }

    @Test
    void roundTripsAllFieldsWithNamesPartiesBlocklistAndHistory() {
        UUID id = UUID.randomUUID();
        UUID debrief = UUID.randomUUID();
        Arbitration saved = arbitrations.save(arbitration(id, BASE).toBuilder()
                .subject(ArbitrationSubject.blocklistEntry(debrief, PLAYER_A, PLAYER_B))
                .claim("Synthetic claim.").judgment("Synthetic judgment.")
                .judge(COMMANDER).judgeAssignedAt(BASE.plusDays(1))
                .party(ArbitrationParty.of(PLAYER_A, ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(PLAYER_B, ArbitrationPartyRole.RESPONDENT))
                .block(ArbitrationBlock.of(PLAYER_B, PLAYER_A, COMMANDER))
                .build());
        history.append(entry(HistoryOwnerType.ARBITRATION, id, ORGA, "Created arbitration"));

        Arbitration loaded = arbitrations.findById(id).orElseThrow();

        assertThat(saved.getVersion()).isZero();
        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getName()).isEqualTo("Syn Arbitration");
        assertThat(loaded.getSubject().type()).isEqualTo(ArbitrationSubjectType.BLOCKLIST_ENTRY);
        assertThat(loaded.getSubject().id()).isEqualTo(debrief);
        assertThat(loaded.getSubject().first()).isEqualTo(PLAYER_A);
        assertThat(loaded.getSubject().second()).isEqualTo(PLAYER_B);
        assertThat(loaded.getClaim()).isEqualTo("Synthetic claim.");
        assertThat(loaded.getJudgment()).isEqualTo("Synthetic judgment.");
        assertThat(loaded.getJudge()).isEqualTo(COMMANDER);
        assertThat(loaded.getJudgeName()).isEqualTo("SYN Commander");
        assertThat(loaded.getJudgeAssignedAt()).isAtSameInstantAs(BASE.plusDays(1));
        assertThat(loaded.getStartedBy()).isEqualTo(ORGA);
        assertThat(loaded.getStartedByName()).isEqualTo("SYN Orga");
        assertThat(loaded.getParties()).extracting(ArbitrationParty::getProfile, ArbitrationParty::getName,
                ArbitrationParty::getRole).containsExactlyInAnyOrder(
                tuple(PLAYER_A, "SYN Player A", ArbitrationPartyRole.CLAIMANT),
                tuple(PLAYER_B, "SYN Player B", ArbitrationPartyRole.RESPONDENT));
        assertThat(loaded.getBlocklist()).hasSize(1);
        assertThat(loaded.getBlocklist().iterator().next().isPair(PLAYER_A, PLAYER_B)).isTrue();
        assertThat(loaded.getBlocklist().iterator().next().addedBy()).isEqualTo(COMMANDER);
        assertThat(loaded.getCreated()).isAtSameInstantAs(BASE);
        assertThat(loaded.getDeleted()).isNull();
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_type = 'ARBITRATION' AND owner_id = ?",
                String.class, id)).containsExactly("Created arbitration");
    }

    @Test
    void findByIdReturnsNothingForAnUnknownIdAndAnUnnamedArbitration() {
        assertThat(arbitrations.findById(UUID.randomUUID())).isEmpty();

        UUID id = UUID.randomUUID();
        arbitrations.save(arbitration(id, BASE));
        deactivate(ORGA);
        assertThat(arbitrations.findById(id).orElseThrow().getStartedByName()).isNull();
        assertThat(arbitrations.findById(id).orElseThrow().getJudge()).isNull();
        assertThat(arbitrations.findById(id).orElseThrow().getJudgeName()).isNull();
    }

    @Test
    void updatesRaiseTheVersionAndReplaceTheParties() {
        UUID id = UUID.randomUUID();
        Arbitration created = arbitrations.save(arbitration(id, BASE)
                .toBuilder().party(ArbitrationParty.of(PLAYER_A, ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(PLAYER_B, ArbitrationPartyRole.RESPONDENT)).build());
        history.append(entry(HistoryOwnerType.ARBITRATION, id, ORGA, "Created"));

        Arbitration updated = arbitrations.save(created.toBuilder().name("Syn Changed").clearParties()
                .party(ArbitrationParty.of(PLAYER_C, ArbitrationPartyRole.WITNESS)).judge(COMMANDER)
                .judgeAssignedAt(BASE).build());
        history.append(entry(HistoryOwnerType.ARBITRATION, id, ORGA, "Modified"));

        assertThat(updated.getVersion()).isEqualTo(1);
        Arbitration loaded = arbitrations.findById(id).orElseThrow();
        assertThat(loaded.getVersion()).isEqualTo(1);
        assertThat(loaded.getName()).isEqualTo("Syn Changed");
        assertThat(loaded.getParties()).extracting(ArbitrationParty::getProfile).containsExactly(PLAYER_C);
        assertThat(loaded.getJudgeName()).isEqualTo("SYN Commander");
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ? ORDER BY data", String.class,
                id)).containsExactly("Created", "Modified");
    }

    @Test
    void refusesAnOutdatedVersionAndStoresNeitherTheArbitrationNorTheEntry() {
        UUID id = UUID.randomUUID();
        Arbitration created = arbitrations.save(arbitration(id, BASE));
        history.append(entry(HistoryOwnerType.ARBITRATION, id, ORGA, "Created"));
        arbitrations.save(created.toBuilder().name("Syn First").build());
        history.append(entry(HistoryOwnerType.ARBITRATION, id, ORGA, "First"));

        // the save is refused before the use case would hand an entry to the history recorder (ADR-053)
        assertThatThrownBy(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            arbitrations.save(created.toBuilder().name("Syn Second").build());
            history.append(entry(HistoryOwnerType.ARBITRATION, id, ORGA, "Second"));
        })).isInstanceOf(ConcurrentChangeException.class);

        assertThat(arbitrations.findById(id).orElseThrow().getName()).isEqualTo("Syn First");
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ? ORDER BY data", String.class,
                id)).containsExactly("Created", "First");
    }

    @Test
    void searchHidesConcludedAndDeletedArbitrationsUnlessRequested() {
        Arbitration active = store(arbitration(UUID.randomUUID(), BASE));
        Arbitration concluded = store(arbitration(UUID.randomUUID(), BASE.plusHours(1)).toBuilder()
                .judgment("Synthetic judgment.").build());
        Arbitration deleted = store(arbitration(UUID.randomUUID(), BASE.plusHours(2)).toBuilder()
                .deleted(BASE.plusDays(1)).build());
        Arbitration both = store(arbitration(UUID.randomUUID(), BASE.plusHours(3)).toBuilder()
                .judgment("Synthetic judgment.").deleted(BASE.plusDays(1)).build());

        assertThat(ids(arbitrations.search(ArbitrationFilter.active(), null, FIRST_PAGE)))
                .containsExactly(active.getId());
        assertThat(ids(arbitrations.search(new ArbitrationFilter(true, false), null, FIRST_PAGE)))
                .containsExactly(concluded.getId(), active.getId());
        assertThat(ids(arbitrations.search(new ArbitrationFilter(false, true), null, FIRST_PAGE)))
                .containsExactly(deleted.getId(), active.getId());
        assertThat(ids(arbitrations.search(EVERYTHING, null, FIRST_PAGE)))
                .containsExactly(both.getId(), deleted.getId(), concluded.getId(), active.getId());
    }

    @Test
    void searchRestrictsToTheArbitrationsOfTheViewer() {
        Arbitration asParty = store(arbitration(UUID.randomUUID(), BASE)
                .toBuilder().party(ArbitrationParty.of(PLAYER_A, ArbitrationPartyRole.CLAIMANT)).build());
        Arbitration asStarter = store(arbitration(UUID.randomUUID(), BASE.plusHours(1)).toBuilder()
                .startedBy(PLAYER_A).build());
        store(arbitration(UUID.randomUUID(), BASE.plusHours(2))
                .toBuilder().party(ArbitrationParty.of(PLAYER_B, ArbitrationPartyRole.CLAIMANT)).build());
        Arbitration asBoth = store(arbitration(UUID.randomUUID(), BASE.plusHours(3)).toBuilder().startedBy(PLAYER_A)
                .party(ArbitrationParty.of(PLAYER_A, ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(PLAYER_C, ArbitrationPartyRole.RESPONDENT)).build());

        Page<Arbitration> result = arbitrations.search(ArbitrationFilter.active(), PLAYER_A, FIRST_PAGE);

        assertThat(ids(result)).containsExactly(asBoth.getId(), asStarter.getId(), asParty.getId());
        assertThat(result.totalElements()).isEqualTo(3);
        assertThat(ids(arbitrations.search(ArbitrationFilter.active(), COMMANDER_2, FIRST_PAGE))).isEmpty();
        assertThat(arbitrations.search(ArbitrationFilter.active(), null, FIRST_PAGE).totalElements()).isEqualTo(4);
    }

    @Test
    void searchOrdersNewestFirstThenByIdAndPages() {
        UUID low = UUID.fromString("00000000-0000-4000-8000-000000000001");
        UUID high = UUID.fromString("00000000-0000-4000-8000-000000000002");
        UUID newest = UUID.fromString("00000000-0000-4000-8000-000000000003");
        store(arbitration(high, BASE));
        store(arbitration(low, BASE));
        store(arbitration(newest, BASE.plusMinutes(1)));

        assertThat(ids(arbitrations.search(ArbitrationFilter.active(), null, FIRST_PAGE)))
                .containsExactly(newest, low, high);
        Page<Arbitration> second = arbitrations.search(ArbitrationFilter.active(), null, new PageRequest(1, 2));
        assertThat(ids(second)).containsExactly(high);
        assertThat(second.totalElements()).isEqualTo(3);
    }

    @Test
    void findsTheActiveArbitrationsOfAJudgeOnly() {
        Arbitration active = store(arbitration(UUID.randomUUID(), BASE).toBuilder().judge(COMMANDER)
                .judgeAssignedAt(BASE).build());
        Arbitration newer = store(arbitration(UUID.randomUUID(), BASE.plusHours(1)).toBuilder().judge(COMMANDER)
                .judgeAssignedAt(BASE).build());
        store(arbitration(UUID.randomUUID(), BASE).toBuilder().judge(COMMANDER).judgeAssignedAt(BASE)
                .judgment("Synthetic judgment.").build());
        store(arbitration(UUID.randomUUID(), BASE).toBuilder().judge(COMMANDER).judgeAssignedAt(BASE)
                .deleted(BASE.plusDays(1)).build());
        store(arbitration(UUID.randomUUID(), BASE).toBuilder().judge(COMMANDER_2).judgeAssignedAt(BASE).build());
        store(arbitration(UUID.randomUUID(), BASE));

        assertThat(arbitrations.findActiveByJudge(COMMANDER)).extracting(Arbitration::getId)
                .containsExactly(active.getId(), newer.getId());
        assertThat(arbitrations.findActiveByJudge(PLAYER_A)).isEmpty();
    }

    @Test
    void findsTheBlocksOfActiveArbitrationsThatNameOneOfTheProfiles() {
        store(arbitration(UUID.randomUUID(), BASE).toBuilder()
                .block(ArbitrationBlock.of(PLAYER_A, PLAYER_B, COMMANDER))
                .block(ArbitrationBlock.of(PLAYER_B, PLAYER_C, COMMANDER)).build());
        store(arbitration(UUID.randomUUID(), BASE).toBuilder()
                .block(ArbitrationBlock.of(PLAYER_A, COMMANDER_2, null)).build());
        store(arbitration(UUID.randomUUID(), BASE).toBuilder().judgment("Synthetic judgment.")
                .block(ArbitrationBlock.of(PLAYER_A, PLAYER_C, COMMANDER)).build());
        store(arbitration(UUID.randomUUID(), BASE).toBuilder().deleted(BASE.plusDays(1))
                .block(ArbitrationBlock.of(PLAYER_A, PLAYER_C, COMMANDER)).build());

        assertThat(arbitrations.findActiveBlocksOf(List.of(PLAYER_A)))
                .containsExactlyInAnyOrder(ArbitrationBlock.of(PLAYER_A, PLAYER_B, null),
                        ArbitrationBlock.of(PLAYER_A, COMMANDER_2, null));
        assertThat(arbitrations.findActiveBlocksOf(List.of(PLAYER_C)))
                .containsExactly(ArbitrationBlock.of(PLAYER_B, PLAYER_C, null));
        assertThat(arbitrations.findActiveBlocksOf(List.of(PLAYER_A, PLAYER_B, PLAYER_C))).hasSize(3);
        assertThat(arbitrations.findActiveBlocksOf(List.of(ORGA))).isEmpty();
        assertThat(arbitrations.findActiveBlocksOf(List.of())).isEmpty();
    }

    @Test
    void readsTheLastAssignmentOfEachJudgeOverAllArbitrations() {
        OffsetDateTime oldest = BASE;
        OffsetDateTime latest = BASE.plusDays(5);
        store(arbitration(UUID.randomUUID(), BASE).toBuilder().judge(COMMANDER).judgeAssignedAt(oldest).build());
        // A deleted and a concluded arbitration count as well.
        store(arbitration(UUID.randomUUID(), BASE).toBuilder().judge(COMMANDER).judgeAssignedAt(latest)
                .deleted(BASE.plusDays(6)).build());
        store(arbitration(UUID.randomUUID(), BASE).toBuilder().judge(COMMANDER_2).judgeAssignedAt(oldest.plusDays(1))
                .judgment("Synthetic judgment.").build());
        // No judge: ignored. Judge PLAYER_A is not asked for.
        store(arbitration(UUID.randomUUID(), BASE));
        store(arbitration(UUID.randomUUID(), BASE).toBuilder().judge(PLAYER_A).judgeAssignedAt(latest).build());

        Map<UUID, OffsetDateTime> result = arbitrations.lastJudgeAssignments(List.of(COMMANDER, COMMANDER_2, PLAYER_B));

        assertThat(result).hasSize(2);
        assertThat(result.get(COMMANDER)).isAtSameInstantAs(latest);
        assertThat(result.get(COMMANDER_2)).isAtSameInstantAs(oldest.plusDays(1));
        assertThat(result).doesNotContainKey(PLAYER_B);
        assertThat(arbitrations.lastJudgeAssignments(List.of())).isEmpty();
    }

    private Arbitration store(final Arbitration arbitration) {
        return arbitrations.save(arbitration);
    }

    private static List<UUID> ids(final Page<Arbitration> page) {
        return page.content().stream().map(Arbitration::getId).toList();
    }

    private static Arbitration arbitration(final UUID id, final OffsetDateTime created) {
        return Arbitration.builder().id(id).created(created).modified(created).name("Syn Arbitration")
                .subject(ArbitrationSubject.debrief(UUID.randomUUID())).claim("Synthetic claim.").startedBy(ORGA)
                .build();
    }
}
