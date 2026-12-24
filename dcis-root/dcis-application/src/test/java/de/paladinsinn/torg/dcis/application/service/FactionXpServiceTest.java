/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.ALPHA_ID;
import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.BETA_ID;
import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.TEXTS;
import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.faction;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ANONYMOUS;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.UNKNOWN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.tooLongEntry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The XP accounts of the factions (ADR-062): public balances, the direct change by judges, orgas, and admins with
 * optimistic locking and a history entry, and the range of a balance. The data is synthetic.
 */
class FactionXpServiceTest {
    private static final OperativeCaller HANDLER = new OperativeCaller("test-handler", Set.of("HANDLER"),
            UUID.fromString("00000000-0000-4000-8000-000000000a08"));

    private DecisionPointFixtures.Accounts accounts;
    private FactionPersistencePort factions;
    private FactionXpService service;

    @BeforeEach
    void setUp() {
        accounts = new DecisionPointFixtures.Accounts();
        factions = DecisionPointFixtures.factions();
        service = new FactionXpService(factions, accounts,
                new HistoryService(mock(HistoryPersistencePort.class), TEXTS, CLOCK), TEXTS, CLOCK);
    }

    @Test
    void aFactionWithoutBookingsHasTheBalanceZero() {
        FactionXp result = service.balance(ALPHA);

        assertThat(result.getBalance()).isZero();
        assertThat(result.getVersion()).isNull();
        assertThat(result.getFaction()).isEqualTo(ALPHA_ID);
        assertThat(result.getSlug()).isEqualTo(ALPHA);
    }

    @Test
    void theBalanceOfAFactionIsTheStoredOne() {
        accounts.put(BETA_ID, BETA, 12);

        FactionXp result = service.balance(BETA);

        assertThat(result.getBalance()).isEqualTo(12);
        assertThat(result.getVersion()).isEqualTo(4);
        assertThat(result.getSlug()).isEqualTo(BETA);
    }

    @Test
    void unknownAndDeletedFactionsHaveNoBalance() {
        when(factions.findBySlug(BETA)).thenReturn(Optional.of(faction(BETA_ID, BETA).delete(CLOCK)));

        assertThatThrownBy(() -> service.balance(UNKNOWN)).isInstanceOf(FactionNotFoundException.class);
        assertThatThrownBy(() -> service.balance(BETA)).isInstanceOf(FactionNotFoundException.class);
        assertThatThrownBy(() -> service.change(BETA, 1, null, null, ORGA))
                .isInstanceOf(FactionNotFoundException.class);
    }

    @Test
    void theBalancesListEveryActiveFactionInTheOrderOfTheSlugs() {
        accounts.put(BETA_ID, null, 7);
        accounts.put(UUID.randomUUID(), "syn-deleted", 99);

        Map<String, FactionXp> result = service.balances();

        assertThat(result).containsOnlyKeys(ALPHA, BETA);
        assertThat(result.keySet()).containsExactly(ALPHA, BETA);
        assertThat(result.get(ALPHA).getBalance()).isZero();
        assertThat(result.get(BETA).getBalance()).isEqualTo(7);
        assertThat(result.get(BETA).getSlug()).isEqualTo(BETA);
    }

    @Test
    void judgeOrgaAndAdminSetABalanceWithAHistoryEntry() {
        FactionXp first = service.change(ALPHA, 10, null, null, JUDGE);
        FactionXp second = service.change(ALPHA, 0, first.getVersion(), "  SYN correction ", ORGA);
        FactionXp third = service.change(ALPHA, FactionXp.MAX_BALANCE, null, null, ADMIN);

        assertThat(first.getBalance()).isEqualTo(10);
        assertThat(first.getVersion()).isZero();
        assertThat(first.getModified()).isEqualTo(NOW);
        assertThat(second.getBalance()).isZero();
        assertThat(third.getBalance()).isEqualTo(FactionXp.MAX_BALANCE);
        assertThat(accounts.entries).extracting(HistoryEntry::getData).containsExactly(
                "Changed XP from 0 to 10", "SYN correction", "Changed XP from 0 to " + FactionXp.MAX_BALANCE);
        HistoryEntry entry = accounts.entries.getFirst();
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.FACTION);
        assertThat(entry.getOwnerId()).isEqualTo(ALPHA_ID);
        assertThat(entry.getCreator()).isEqualTo(JUDGE_ID);
        assertThat(entry.getType()).isEqualTo(HistoryType.PUBLIC);
    }

    @Test
    void aChangeOfAnOutdatedVersionIsRefused() {
        accounts.put(ALPHA_ID, ALPHA, 5);

        assertThatThrownBy(() -> service.change(ALPHA, 6, 3, null, ORGA))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, error -> {
                    assertThat(error.getType()).isEqualTo(HistoryOwnerType.FACTION);
                    assertThat(error.getId()).isEqualTo(ALPHA_ID);
                });
        // an account without bookings has no version: a user who opened it with a version is refused as well
        assertThatThrownBy(() -> service.change(BETA, 6, 0, null, ORGA))
                .isInstanceOf(ConcurrentChangeException.class);
        assertThat(service.change(ALPHA, 6, 4, null, ORGA).getBalance()).isEqualTo(6);
    }

    @Test
    void aBalanceStaysInItsRange() {
        assertThatThrownBy(() -> service.change(ALPHA, -1, null, tooLongEntry(), ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error ->
                        assertThat(error.violationCodes()).containsExactly(
                                Violation.of("balance", Violation.RANGE, 0, FactionXp.MAX_BALANCE),
                                Violation.of("historyEntry", Violation.LENGTH, 1, HistoryEntry.MAX_DATA_LENGTH)));
        assertThatThrownBy(() -> service.change(ALPHA, FactionXp.MAX_BALANCE + 1, null, null, ORGA))
                .isInstanceOf(InvalidDecisionPointException.class);
        assertThat(accounts.entries).isEmpty();
    }

    @Test
    void handlersCommandersAndAnonymousCallersSetNoBalance() {
        for (OperativeCaller caller : List.of(HANDLER, COMMANDER, ANONYMOUS)) {
            assertThatThrownBy(() -> service.change(ALPHA, 1, null, null, caller))
                    .as(caller.name()).isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThat(accounts.stored).isEmpty();
    }

    @Test
    void theServiceRequiresAllCollaborators() {
        HistoryService texts = new HistoryService(mock(HistoryPersistencePort.class), TEXTS, CLOCK);

        assertThatNullPointerException().isThrownBy(() -> new FactionXpService(null, accounts, texts, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionXpService(factions, null, texts, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionXpService(factions, accounts, null, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionXpService(factions, accounts, texts, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new FactionXpService(factions, accounts, texts, TEXTS, null));
    }
}
