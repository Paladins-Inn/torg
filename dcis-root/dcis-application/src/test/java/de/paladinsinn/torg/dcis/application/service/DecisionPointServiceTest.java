/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointPolicy;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.ALPHA_ID;
import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.BETA_ID;
import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.TEXTS;
import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.draft;
import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.faction;
import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.stored;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ANONYMOUS;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CATALOG;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.UNKNOWN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.tooLongEntry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The use cases of the decision points (ADR-062): rights per role, validation, optimistic locking, history entries,
 * soft delete, and the XP booking of ratings and new ratings. The data is synthetic.
 */
class DecisionPointServiceTest {
    private static final OperativeCaller HANDLER = new OperativeCaller("test-handler", Set.of("HANDLER"),
            UUID.fromString("00000000-0000-4000-8000-000000000a08"));
    private static final PageRequest PAGE = new PageRequest(0, 10);

    private DecisionPointFixtures.Points points;
    private DecisionPointFixtures.Accounts accounts;
    private FactionPersistencePort factions;
    private DecisionPointService service;

    @BeforeEach
    void setUp() {
        points = new DecisionPointFixtures.Points();
        accounts = new DecisionPointFixtures.Accounts();
        factions = DecisionPointFixtures.factions();
        service = new DecisionPointService(points, factions, accounts, CATALOG, new DecisionPointPolicy(),
                new HistoryService(mock(HistoryPersistencePort.class), TEXTS, CLOCK), TEXTS, CLOCK);
    }

    private DecisionPoint due() {
        return points.put(stored(NOW));
    }

    private static Map<String, Integer> xp(final int alpha, final int beta) {
        return Map.of(ALPHA, alpha, BETA, beta);
    }

    // ---- create ----

    @Test
    void orgaAndAdminCreateADecisionPointWithItsHistoryEntry() {
        DecisionPoint created = service.create(draft(), null, ORGA);
        DecisionPoint byAdmin = service.create(draft(), "  SYN entry  ", ADMIN);

        assertThat(created.getId()).isNotNull();
        assertThat(created.getVersion()).isZero();
        assertThat(created.getCreated()).isEqualTo(NOW);
        assertThat(created.isRated()).isFalse();
        assertThat(created.getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
        assertThat(points.entries).extracting(HistoryEntry::getData)
                .containsExactly("Created decision point", "SYN entry");
        HistoryEntry entry = points.entries.getFirst();
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.DECISION_POINT);
        assertThat(entry.getOwnerId()).isEqualTo(created.getId());
        assertThat(entry.getCreator()).isEqualTo(ORGA_ID);
        assertThat(entry.getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(byAdmin.getId()).isNotEqualTo(created.getId());
    }

    @Test
    void judgeCommanderHandlerAndAnonymousCreateNoDecisionPoint() {
        for (OperativeCaller caller : List.of(JUDGE, COMMANDER, HANDLER, ANONYMOUS)) {
            assertThatThrownBy(() -> service.create(draft(), null, caller))
                    .as(caller.name()).isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThat(points.stored).isEmpty();
    }

    @Test
    void anInvalidNewDecisionPointIsRefusedWithAllViolations() {
        DecisionPoint invalid = draft().toBuilder().target(NOW).faction(UNKNOWN).build();

        assertThatThrownBy(() -> service.create(invalid, tooLongEntry(), ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error ->
                        assertThat(error.violationCodes()).containsExactly(
                                Violation.of("target", Violation.NOT_IN_FUTURE),
                                Violation.of("factions", Violation.UNKNOWN_FACTION, UNKNOWN),
                                Violation.of("historyEntry", Violation.LENGTH, 1, HistoryEntry.MAX_DATA_LENGTH)));
        assertThat(points.stored).isEmpty();
    }

    // ---- update ----

    @Test
    void orgaChangesADecisionPointWithTheVersionItOpened() {
        DecisionPoint stored = points.put(stored(NOW.plusDays(30)));
        DecisionPoint changes = draft().toBuilder().version(0).name("SYN Changed").clearFactions().faction(ALPHA)
                .target(NOW.minusDays(1)).build();

        DecisionPoint result = service.update(stored.getId(), changes, null, ADMIN);

        assertThat(result.getName()).isEqualTo("SYN Changed");
        assertThat(result.getFactions()).containsExactly(ALPHA);
        // a change may move the target time into the past
        assertThat(result.getTarget()).isEqualTo(NOW.minusDays(1));
        assertThat(result.getVersion()).isEqualTo(1);
        assertThat(points.entries).extracting(HistoryEntry::getData).containsExactly("Modified decision point");
        // without a version the check is skipped
        assertThat(service.update(stored.getId(), draft(), "SYN", ORGA).getVersion()).isEqualTo(2);
    }

    @Test
    void aChangeOfAnOutdatedVersionIsRefused() {
        DecisionPoint stored = points.put(stored(NOW.plusDays(30)).toBuilder().version(3).build());

        assertThatThrownBy(() -> service.update(stored.getId(), draft().toBuilder().version(2).build(), null, ORGA))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, error -> {
                    assertThat(error.getType()).isEqualTo(HistoryOwnerType.DECISION_POINT);
                    assertThat(error.getId()).isEqualTo(stored.getId());
                });
        assertThat(points.entries).isEmpty();
    }

    @Test
    void onlyOrgaAndAdminChangeAnActiveDecisionPoint() {
        DecisionPoint stored = points.put(stored(NOW.plusDays(30)));
        DecisionPoint deleted = points.put(stored(NOW.plusDays(30)).delete(CLOCK));

        assertThatThrownBy(() -> service.update(stored.getId(), draft(), null, JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(deleted.getId(), draft(), null, ORGA))
                .isInstanceOf(DecisionPointNotFoundException.class);
        UUID missing = UUID.randomUUID();
        assertThatThrownBy(() -> service.update(missing, draft(), null, ORGA))
                .isInstanceOfSatisfying(DecisionPointNotFoundException.class,
                        error -> assertThat(error.getId()).isEqualTo(missing));
    }

    @Test
    void theFactionsOfARatedPointStayAndAddedFactionsMustBeKnown() {
        DecisionPoint rated = points.put(stored(NOW).withRating(List.of(), CLOCK));
        DecisionPoint unrated = points.put(stored(NOW.plusDays(1)).toBuilder().faction("syn-retired").build());

        assertThatThrownBy(() -> service.update(rated.getId(),
                draft().toBuilder().clearFactions().faction(ALPHA).build(), null, ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(Violation.of("factions", Violation.DECISION_POINT_RATED)));
        // a stored faction that is no longer known stays valid, an added unknown one does not
        assertThat(service.update(unrated.getId(), unrated, null, ORGA).getFactions()).contains("syn-retired");
        assertThatThrownBy(() -> service.update(unrated.getId(), unrated.toBuilder().version(null).faction(UNKNOWN)
                .build(), null, ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(Violation.of("factions", Violation.UNKNOWN_FACTION,
                        UNKNOWN)));
    }

    // ---- delete and restore ----

    @Test
    void orgaDeletesADecisionPointAndKeepsItsRating() {
        DecisionPoint rated = points.put(stored(NOW).withRating(List.of(new FactionAward(ALPHA, 2, 2)), CLOCK));

        service.delete(rated.getId(), ORGA);
        service.delete(rated.getId(), ADMIN);
        service.delete(UUID.randomUUID(), ORGA);

        DecisionPoint deleted = points.stored.get(rated.getId());
        assertThat(deleted.isDeleted()).isTrue();
        assertThat(deleted.getAwards()).hasSize(1);
        assertThat(accounts.stored).isEmpty();
        assertThat(points.entries).extracting(HistoryEntry::getData).containsExactly("Deleted decision point");
    }

    @Test
    void orgaRestoresADeletedDecisionPoint() {
        DecisionPoint deleted = points.put(stored(NOW).delete(CLOCK));
        DecisionPoint active = points.put(stored(NOW));

        DecisionPoint restored = service.restore(deleted.getId(), ADMIN);
        DecisionPoint unchanged = service.restore(active.getId(), ORGA);

        assertThat(restored.isDeleted()).isFalse();
        assertThat(unchanged).isSameAs(active);
        assertThat(points.entries).extracting(HistoryEntry::getData).containsExactly("Restored decision point");
        assertThatThrownBy(() -> service.restore(UUID.randomUUID(), ORGA))
                .isInstanceOf(DecisionPointNotFoundException.class);
    }

    @Test
    void onlyOrgaAndAdminDeleteAndRestore() {
        DecisionPoint point = points.put(stored(NOW));

        for (OperativeCaller caller : List.of(JUDGE, COMMANDER, HANDLER, ANONYMOUS)) {
            assertThatThrownBy(() -> service.delete(point.getId(), caller))
                    .isInstanceOf(OperativeAccessDeniedException.class);
            assertThatThrownBy(() -> service.restore(point.getId(), caller))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThat(points.entries).isEmpty();
    }

    // ---- reading ----

    @Test
    void anUnratedPointIsVisibleToOrgaAdminAndJudgeOnly() {
        DecisionPoint unrated = points.put(stored(NOW));

        for (OperativeCaller caller : List.of(ORGA, ADMIN, JUDGE)) {
            assertThat(service.findById(unrated.getId(), false, caller)).as(caller.name()).isPresent();
        }
        for (OperativeCaller caller : List.of(COMMANDER, HANDLER, ANONYMOUS)) {
            assertThat(service.findById(unrated.getId(), false, caller)).as(caller.name()).isEmpty();
        }
    }

    @Test
    void aRatedPointIsVisibleToEverybodyUntilItIsDeleted() {
        DecisionPoint rated = points.put(stored(NOW).withRating(List.of(), CLOCK));
        DecisionPoint deleted = points.put(stored(NOW).withRating(List.of(), CLOCK).delete(CLOCK));

        for (OperativeCaller caller : List.of(ANONYMOUS, HANDLER, COMMANDER, JUDGE)) {
            assertThat(service.findById(rated.getId(), false, caller)).as(caller.name()).isPresent();
            assertThat(service.findById(deleted.getId(), false, caller)).as(caller.name()).isEmpty();
        }
        assertThat(service.findById(deleted.getId(), true, JUDGE)).isPresent();
        assertThatThrownBy(() -> service.findById(deleted.getId(), true, HANDLER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThat(service.findById(UUID.randomUUID(), false, ORGA)).isEmpty();
    }

    @Test
    void theSearchReturnsRatedPointsOnlyToTheCallersWhoDoNotReadAll() {
        points.put(stored(NOW));
        points.put(stored(NOW).withRating(List.of(), CLOCK));

        Page<DecisionPoint> forHandler = service.search(DecisionPointFilter.all(), PAGE, HANDLER);
        assertThat(points.lastRatedOnly).isTrue();
        assertThat(forHandler.content()).hasSize(1);
        Page<DecisionPoint> forJudge = service.search(new DecisionPointFilter("syn", ALPHA, null, true), PAGE, JUDGE);
        assertThat(points.lastRatedOnly).isFalse();
        assertThat(points.lastNow).isEqualTo(NOW);
        assertThat(points.lastFilter.faction()).isEqualTo(ALPHA);
        assertThat(forJudge.content()).hasSize(2);
        assertThatThrownBy(() -> service.search(new DecisionPointFilter(null, null, null, true), PAGE, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.search(new DecisionPointFilter(null, UNKNOWN, null, false), PAGE, ORGA))
                .isInstanceOf(UnknownFactionException.class);
    }

    @Test
    void theHomePageListsTheRatedPointsOfAFaction() {
        points.put(stored(NOW).withRating(List.of(), CLOCK));

        Page<DecisionPoint> result = service.ratedOfFaction(BETA, PAGE);

        assertThat(result.content()).hasSize(1);
        assertThat(points.lastRatedOnly).isTrue();
        assertThat(points.lastFilter).isEqualTo(new DecisionPointFilter(null, BETA, DecisionPointState.RATED, false));
        assertThatThrownBy(() -> service.ratedOfFaction(UNKNOWN, PAGE)).isInstanceOf(UnknownFactionException.class);
    }

    @Test
    void aDraftStartsNowAndEndsThreeMonthsLater() {
        DecisionPoint withFaction = service.newDecisionPoint(ALPHA);
        DecisionPoint withoutFaction = service.newDecisionPoint(null);

        assertThat(withFaction.getEarliestStart()).isEqualTo(NOW);
        assertThat(withFaction.getTarget()).isEqualTo(NOW.plusMonths(3));
        assertThat(withFaction.getFactions()).containsExactly(ALPHA);
        assertThat(withoutFaction.getFactions()).isEmpty();
        assertThat(service.state(stored(NOW))).isEqualTo(DecisionPointState.DUE);
        assertThat(service.state(stored(NOW.plusDays(1)))).isEqualTo(DecisionPointState.OPEN);
    }

    // ---- rating ----

    @Test
    void theFirstRatingAddsTheXpToTheAccountsOfTheFactions() {
        DecisionPoint due = due();
        accounts.put(BETA_ID, BETA, 10);

        DecisionPoint result = service.rate(due.getId(), xp(3, 5), 0, null, ORGA);

        assertThat(result.isRated()).isTrue();
        assertThat(result.getRated()).isEqualTo(NOW);
        assertThat(result.getAwards()).containsExactly(new FactionAward(ALPHA, 3, 3), new FactionAward(BETA, 5, 15));
        assertThat(accounts.stored.get(ALPHA_ID).getBalance()).isEqualTo(3);
        assertThat(accounts.stored.get(BETA_ID).getBalance()).isEqualTo(15);
        assertThat(accounts.entries).extracting(HistoryEntry::getData).containsExactly(
                "Booked 3 XP for decision point " + due.getId() + ", balance 3",
                "Booked 5 XP for decision point " + due.getId() + ", balance 15");
        assertThat(accounts.entries).allSatisfy(entry -> {
            assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.FACTION);
            assertThat(entry.getType()).isEqualTo(HistoryType.PUBLIC);
            assertThat(entry.getCreator()).isEqualTo(ORGA_ID);
        });
        assertThat(accounts.entries).extracting(HistoryEntry::getOwnerId).containsExactly(ALPHA_ID, BETA_ID);
        assertThat(points.entries).extracting(HistoryEntry::getData).containsExactly("Rated decision point");
    }

    @Test
    void aNewRatingBooksTheDifference() {
        DecisionPoint due = due();
        service.rate(due.getId(), xp(3, 5), null, null, ORGA);
        // a judge changed the balance of alpha meanwhile
        accounts.stored.put(ALPHA_ID, accounts.stored.get(ALPHA_ID).toBuilder().balance(20).build());

        DecisionPoint result = service.rate(due.getId(), xp(1, 5), null, " SYN correction ", ADMIN);

        assertThat(result.getAwards()).containsExactly(new FactionAward(ALPHA, 1, 18), new FactionAward(BETA, 5, 5));
        assertThat(accounts.entries).extracting(HistoryEntry::getData).endsWith(
                "Booked -2 XP for decision point " + due.getId() + ", balance 18",
                "Booked 0 XP for decision point " + due.getId() + ", balance 5");
        assertThat(points.entries).extracting(HistoryEntry::getData)
                .containsExactly("Rated decision point", "SYN correction");
        // without a text of the user, a new rating writes its default
        service.rate(due.getId(), xp(1, 6), null, null, ORGA);
        assertThat(points.entries.getLast().getData()).isEqualTo("Changed the rating of decision point");
    }

    @Test
    void aNewRatingThatWouldMakeABalanceNegativeIsRefused() {
        DecisionPoint due = due();
        service.rate(due.getId(), xp(10, 5), null, null, ORGA);
        // a judge lowered the balance of alpha meanwhile: removing 8 XP would leave -6 (decision F45)
        accounts.stored.put(ALPHA_ID, accounts.stored.get(ALPHA_ID).toBuilder().balance(2).build());
        int bookings = accounts.entries.size();

        assertThatThrownBy(() -> service.rate(due.getId(), xp(2, 0), null, null, ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(Violation.of("xp." + ALPHA, Violation.XP_NEGATIVE, ALPHA)));
        assertThat(accounts.entries).hasSize(bookings);
        assertThat(accounts.stored.get(ALPHA_ID).getBalance()).isEqualTo(2);
        assertThat(accounts.stored.get(BETA_ID).getBalance()).isEqualTo(5);
        assertThat(points.stored.get(due.getId()).getAwards())
                .containsExactly(new FactionAward(ALPHA, 10, 10), new FactionAward(BETA, 5, 5));

        // down to exactly 0 is allowed
        assertThat(service.rate(due.getId(), xp(8, 0), null, null, ORGA).getAwards())
                .containsExactly(new FactionAward(ALPHA, 8, 0), new FactionAward(BETA, 0, 0));
    }

    @Test
    void aRatedPointMayBeRatedAgainBeforeItsTarget() {
        DecisionPoint rated = points.put(stored(NOW.plusDays(5)).withRating(
                List.of(new FactionAward(ALPHA, 2, 2), new FactionAward(BETA, 2, 2)), CLOCK));

        assertThat(service.rate(rated.getId(), xp(4, 2), null, null, ORGA).getAwards())
                .containsExactly(new FactionAward(ALPHA, 4, 2), new FactionAward(BETA, 2, 0));
    }

    @Test
    void aPointIsNotRatedBeforeItsTargetTime() {
        DecisionPoint open = points.put(stored(NOW.plusSeconds(1)));

        assertThatThrownBy(() -> service.rate(open.getId(), xp(1, 1), null, null, ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(Violation.of("target", Violation.DECISION_POINT_NOT_DUE)));
        assertThat(accounts.stored).isEmpty();
        assertThat(points.stored.get(open.getId()).isRated()).isFalse();
    }

    @Test
    void anIncompleteRatingBooksNothing() {
        DecisionPoint due = due();
        Map<String, Integer> foreign = new HashMap<>(xp(1, 1));
        foreign.put(UNKNOWN, 1);

        assertThatThrownBy(() -> service.rate(due.getId(), null, null, null, ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(
                        Violation.of("xp." + ALPHA, Violation.REQUIRED), Violation.of("xp." + BETA, Violation.REQUIRED)));
        assertThatThrownBy(() -> service.rate(due.getId(), foreign, null, tooLongEntry(), ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(
                        Violation.of("xp", Violation.FACTION_NOT_IN_DECISION_POINT, UNKNOWN),
                        Violation.of("historyEntry", Violation.LENGTH, 1, HistoryEntry.MAX_DATA_LENGTH)));
        assertThat(accounts.entries).isEmpty();
        assertThat(points.entries).isEmpty();
    }

    @Test
    void aDeletedFactionCanNotBeRated() {
        DecisionPoint due = due();
        when(factions.findBySlug(BETA)).thenReturn(Optional.of(faction(BETA_ID, BETA).delete(CLOCK)));
        DecisionPoint other = points.put(stored(NOW).toBuilder().faction("syn-gone").build());

        assertThatThrownBy(() -> service.rate(due.getId(), xp(1, 1), null, null, ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(Violation.of("factions", Violation.UNKNOWN_FACTION, BETA)));
        Map<String, Integer> all = new HashMap<>(xp(1, 1));
        all.put("syn-gone", 1);
        assertThatThrownBy(() -> service.rate(other.getId(), all, null, null, ORGA))
                .isInstanceOf(InvalidDecisionPointException.class);
        assertThat(accounts.entries).isEmpty();
    }

    @Test
    void aRatingOfAnOutdatedVersionOrADeletedPointIsRefused() {
        DecisionPoint due = due();
        DecisionPoint deleted = points.put(stored(NOW).delete(CLOCK));

        assertThatThrownBy(() -> service.rate(due.getId(), xp(1, 1), 7, null, ORGA))
                .isInstanceOf(ConcurrentChangeException.class);
        assertThatThrownBy(() -> service.rate(deleted.getId(), xp(1, 1), null, null, ORGA))
                .isInstanceOf(DecisionPointNotFoundException.class);
        assertThat(accounts.entries).isEmpty();
    }

    @Test
    void onlyOrgaAndAdminRate() {
        DecisionPoint due = due();

        for (OperativeCaller caller : List.of(JUDGE, COMMANDER, HANDLER, ANONYMOUS)) {
            assertThatThrownBy(() -> service.rate(due.getId(), xp(1, 1), null, null, caller))
                    .as(caller.name()).isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThat(accounts.entries).isEmpty();
    }

    @Test
    void theServiceRequiresAllCollaborators() {
        HistoryService texts = new HistoryService(mock(HistoryPersistencePort.class), TEXTS, CLOCK);
        DecisionPointPolicy policy = new DecisionPointPolicy();

        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(null, factions, accounts, CATALOG,
                policy, texts, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, null, accounts, CATALOG,
                policy, texts, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, null, CATALOG,
                policy, texts, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, accounts, null,
                policy, texts, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, accounts, CATALOG,
                null, texts, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, accounts, CATALOG,
                policy, null, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, accounts, CATALOG,
                policy, texts, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, accounts, CATALOG,
                policy, texts, TEXTS, null));
    }
}
