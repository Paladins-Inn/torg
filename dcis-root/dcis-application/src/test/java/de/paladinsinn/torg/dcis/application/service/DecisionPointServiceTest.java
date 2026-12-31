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
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointShown;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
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
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.FactionXpEvent;
import de.paladinsinn.torg.dcis.domain.event.DecisionPointEvent;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.LongTextChangedException;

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
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The use cases of the decision points (ADR-062): rights per role, validation, optimistic locking, history entries,
 * soft delete, and the XP booking of ratings and new ratings. The data is synthetic.
 */
class DecisionPointServiceTest {
    /** The long text of the decision points of the fixtures. */
    private static final String TEXT = "Synthetic world history.";

    private static final OperativeCaller HANDLER = new OperativeCaller("test-handler", Set.of("HANDLER"),
            UUID.fromString("00000000-0000-4000-8000-000000000a08"));
    private static final PageRequest PAGE = new PageRequest(0, 10);

    private DecisionPointFixtures.Points points;
    private DecisionPointFixtures.Accounts accounts;
    private FactionPersistencePort factions;
    private ArbitrationFixtures.RecordingEvents events;
    private DecisionPointService service;

    @BeforeEach
    void setUp() {
        points = new DecisionPointFixtures.Points();
        accounts = new DecisionPointFixtures.Accounts();
        factions = DecisionPointFixtures.factions();
        events = DecisionPointFixtures.events(points, accounts);
        service = new DecisionPointService(points, factions, accounts, CATALOG, new DecisionPointPolicy(),
                events, CLOCK, () -> Campaign.START);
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
                .containsExactly("Created world history", "SYN entry");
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
    void orgaChangesADecisionPoint() {
        DecisionPoint stored = points.put(stored(NOW.plusDays(30)));
        DecisionPoint changes = draft().toBuilder().version(0).name("SYN Changed").clearFactions().faction(ALPHA)
                .target(NOW.minusDays(1)).build();

        DecisionPoint result = service.update(stored.getId(), changes, null, null, ADMIN);

        assertThat(result.getName()).isEqualTo("SYN Changed");
        assertThat(result.getFactions()).containsExactly(ALPHA);
        // a change may move the target time into the past
        assertThat(result.getTarget()).isEqualTo(NOW.minusDays(1));
        assertThat(result.getVersion()).isEqualTo(1);
        assertThat(points.entries).extracting(HistoryEntry::getData).containsExactly("Modified world history");
        assertThat(service.update(stored.getId(), draft(), null, "SYN", ORGA).getVersion()).isEqualTo(2);
    }

    /** The version of the change has no effect: the last save wins (ADR-062). */
    @Test
    void theLastSaveWins() {
        DecisionPoint stored = points.put(stored(NOW.plusDays(30)).toBuilder().version(3).build());

        assertThat(service.update(stored.getId(), draft().toBuilder().version(2).name("SYN Later").build(),
                new DecisionPointShown(false, stored.getFactions()), null, ORGA).getName()).isEqualTo("SYN Later");
    }

    /** A rating makes the decision point public, so nobody changes it without knowing that. */
    @Test
    void aFormThatShowedAnotherStateOfTheRatingIsRefused() {
        DecisionPoint rated = points.put(stored(NOW).withRating(List.of(), CLOCK));

        assertThatThrownBy(() -> service.update(rated.getId(), draft(),
                new DecisionPointShown(false, rated.getFactions()), null, ORGA))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, error -> {
                    assertThat(error.getType()).isEqualTo(HistoryOwnerType.DECISION_POINT);
                    assertThat(error.getId()).isEqualTo(rated.getId());
                });
        assertThat(points.entries).isEmpty();
    }

    @Test
    void aFormDoesNotBringBackAFactionThatSomebodyElseRemoved() {
        DecisionPoint stored = points.put(stored(NOW.plusDays(30)).toBuilder().clearFactions().faction(BETA).build());

        assertThat(service.update(stored.getId(), draft().toBuilder().clearFactions().faction(ALPHA).faction(BETA)
                .build(), new DecisionPointShown(false, Set.of(ALPHA, BETA)), null, ORGA).getFactions())
                .containsExactly(BETA);
    }

    @Test
    void onlyOrgaAndAdminChangeAnActiveDecisionPoint() {
        DecisionPoint stored = points.put(stored(NOW.plusDays(30)));
        DecisionPoint deleted = points.put(stored(NOW.plusDays(30)).delete(CLOCK));

        assertThatThrownBy(() -> service.update(stored.getId(), draft(), null, null, JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(deleted.getId(), draft(), null, null, ORGA))
                .isInstanceOf(DecisionPointNotFoundException.class);
        UUID missing = UUID.randomUUID();
        assertThatThrownBy(() -> service.update(missing, draft(), null, null, ORGA))
                .isInstanceOfSatisfying(DecisionPointNotFoundException.class,
                        error -> assertThat(error.getId()).isEqualTo(missing));
    }

    @Test
    void theFactionsOfARatedPointStayAndAddedFactionsMustBeKnown() {
        DecisionPoint rated = points.put(stored(NOW).withRating(List.of(), CLOCK));
        DecisionPoint unrated = points.put(stored(NOW.plusDays(1)).toBuilder().faction("syn-retired").build());

        assertThatThrownBy(() -> service.update(rated.getId(),
                draft().toBuilder().clearFactions().faction(ALPHA).build(), null, null, ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(Violation.of("factions", Violation.DECISION_POINT_RATED)));
        // a stored faction that is no longer known stays valid, an added unknown one does not
        assertThat(service.update(unrated.getId(), unrated, null, null, ORGA).getFactions()).contains("syn-retired");
        assertThatThrownBy(() -> service.update(unrated.getId(), unrated.toBuilder().version(null).faction(UNKNOWN)
                .build(), null, null, ORGA))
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
        assertThat(points.entries).extracting(HistoryEntry::getData).containsExactly("Deleted world history");
    }

    @Test
    void orgaRestoresADeletedDecisionPoint() {
        DecisionPoint deleted = points.put(stored(NOW).delete(CLOCK));
        DecisionPoint active = points.put(stored(NOW));

        DecisionPoint restored = service.restore(deleted.getId(), ADMIN);
        DecisionPoint unchanged = service.restore(active.getId(), ORGA);

        assertThat(restored.isDeleted()).isFalse();
        assertThat(unchanged).isSameAs(active);
        assertThat(points.entries).extracting(HistoryEntry::getData).containsExactly("Restored world history");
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

        DecisionPoint result = service.rate(due.getId(), xp(3, 5), null, TEXT, null, ORGA);

        assertThat(result.isRated()).isTrue();
        assertThat(result.getRated()).isEqualTo(NOW);
        assertThat(result.getAwards()).containsExactly(new FactionAward(ALPHA, 3, 3), new FactionAward(BETA, 5, 15));
        assertThat(accounts.stored.get(ALPHA_ID).getBalance()).isEqualTo(3);
        assertThat(accounts.stored.get(BETA_ID).getBalance()).isEqualTo(15);
        assertThat(accounts.entries).extracting(HistoryEntry::getData).containsExactly(
                "Booked 3 XP for world history " + due.getId() + ", balance 3",
                "Booked 5 XP for world history " + due.getId() + ", balance 15");
        assertThat(accounts.entries).allSatisfy(entry -> {
            assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.FACTION);
            assertThat(entry.getType()).isEqualTo(HistoryType.PUBLIC);
            assertThat(entry.getCreator()).isEqualTo(ORGA_ID);
        });
        assertThat(accounts.entries).extracting(HistoryEntry::getOwnerId).containsExactly(ALPHA_ID, BETA_ID);
        assertThat(points.entries).extracting(HistoryEntry::getData).containsExactly("Rated world history");
    }

    /** The second submit of the same form shows the state before the first one, so it books nothing (ADR-062). */
    @Test
    void aDoubleSubmitOfARatingBooksOnce() {
        DecisionPoint due = due();
        service.rate(due.getId(), xp(3, 5), Map.of(), TEXT, null, ORGA);

        assertThatThrownBy(() -> service.rate(due.getId(), xp(3, 5), Map.of(), TEXT, null, ORGA))
                .isInstanceOf(ConcurrentChangeException.class);
        assertThat(accounts.stored.get(ALPHA_ID).getBalance()).isEqualTo(3);
        assertThat(accounts.entries).hasSize(2);
    }

    /** The rating publishes the long text, so it needs exactly the text that the organiser read (ADR-062). */
    @Test
    void aRatingOfAnUnreadLongTextIsRefused() {
        DecisionPoint due = points.put(due().toBuilder().longText("## SYN\n\nNew *story*.").build());

        for (String read : new String[] {null, "", TEXT, "## SYN\n\nNew story."}) {
            assertThatThrownBy(() -> service.rate(due.getId(), xp(3, 5), null, read, null, ORGA))
                    .isInstanceOfSatisfying(LongTextChangedException.class, error -> {
                        assertThat(error.getType()).isEqualTo(HistoryOwnerType.DECISION_POINT);
                        assertThat(error.getId()).isEqualTo(due.getId());
                    });
        }
        assertThat(accounts.entries).isEmpty();
        assertThat(points.stored.get(due.getId()).isRated()).isFalse();

        // A browser sends each line break as CR LF.
        assertThat(service.rate(due.getId(), xp(3, 5), null, "## SYN\r\n\r\nNew *story*.", null, ORGA).isRated())
                .isTrue();
    }

    /** Without a long text there is nothing to publish: the rule of the rating refuses it. */
    @Test
    void aRatingWithoutALongTextIsInvalid() {
        for (String empty : new String[] {null, " "}) {
            DecisionPoint due = points.put(due().toBuilder().longText(empty).build());

            assertThatThrownBy(() -> service.rate(due.getId(), xp(3, 5), null, null, null, ORGA))
                    .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                            error.violationCodes()).containsExactly(Violation.of("longText", Violation.REQUIRED)));
        }
    }

    @Test
    void aNewRatingBooksTheDifference() {
        DecisionPoint due = due();
        service.rate(due.getId(), xp(3, 5), null, TEXT, null, ORGA);
        // a judge changed the balance of alpha meanwhile
        accounts.stored.put(ALPHA_ID, accounts.stored.get(ALPHA_ID).toBuilder().balance(20).build());

        DecisionPoint result = service.rate(due.getId(), xp(1, 5), xp(3, 5), TEXT, " SYN correction ", ADMIN);

        assertThat(result.getAwards()).containsExactly(new FactionAward(ALPHA, 1, 18), new FactionAward(BETA, 5, 5));
        assertThat(accounts.entries).extracting(HistoryEntry::getData).endsWith(
                "Booked -2 XP for world history " + due.getId() + ", balance 18",
                "Booked 0 XP for world history " + due.getId() + ", balance 5");
        assertThat(points.entries).extracting(HistoryEntry::getData)
                .containsExactly("Rated world history", "SYN correction");
        // without a text of the user, a new rating writes its default
        service.rate(due.getId(), xp(1, 6), xp(1, 5), TEXT, null, ORGA);
        assertThat(points.entries.getLast().getData()).isEqualTo("Changed the rating of world history");
    }

    @Test
    void aNewRatingThatWouldMakeABalanceNegativeIsRefused() {
        DecisionPoint due = due();
        service.rate(due.getId(), xp(10, 5), null, TEXT, null, ORGA);
        // a judge lowered the balance of alpha meanwhile: removing 8 XP would leave -6 (decision F45)
        accounts.stored.put(ALPHA_ID, accounts.stored.get(ALPHA_ID).toBuilder().balance(2).build());
        int bookings = accounts.entries.size();

        assertThatThrownBy(() -> service.rate(due.getId(), xp(2, 0), xp(10, 5), TEXT, null, ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(Violation.of("xp." + ALPHA, Violation.XP_NEGATIVE, ALPHA)));
        assertThat(accounts.entries).hasSize(bookings);
        assertThat(accounts.stored.get(ALPHA_ID).getBalance()).isEqualTo(2);
        assertThat(accounts.stored.get(BETA_ID).getBalance()).isEqualTo(5);
        assertThat(points.stored.get(due.getId()).getAwards())
                .containsExactly(new FactionAward(ALPHA, 10, 10), new FactionAward(BETA, 5, 5));

        // down to exactly 0 is allowed
        assertThat(service.rate(due.getId(), xp(8, 0), xp(10, 5), TEXT, null, ORGA).getAwards())
                .containsExactly(new FactionAward(ALPHA, 8, 0), new FactionAward(BETA, 0, 0));
    }

    @Test
    void aRatedPointMayBeRatedAgainBeforeItsTarget() {
        DecisionPoint rated = points.put(stored(NOW.plusDays(5)).withRating(
                List.of(new FactionAward(ALPHA, 2, 2), new FactionAward(BETA, 2, 2)), CLOCK));

        assertThat(service.rate(rated.getId(), xp(4, 2), xp(2, 2), TEXT, null, ORGA).getAwards())
                .containsExactly(new FactionAward(ALPHA, 4, 2), new FactionAward(BETA, 2, 0));
    }

    @Test
    void aPointIsNotRatedBeforeItsTargetTime() {
        DecisionPoint open = points.put(stored(NOW.plusSeconds(1)));

        assertThatThrownBy(() -> service.rate(open.getId(), xp(1, 1), null, TEXT, null, ORGA))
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

        assertThatThrownBy(() -> service.rate(due.getId(), null, null, TEXT, null, ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(
                        Violation.of("xp." + ALPHA, Violation.REQUIRED), Violation.of("xp." + BETA, Violation.REQUIRED)));
        assertThatThrownBy(() -> service.rate(due.getId(), foreign, null, TEXT, tooLongEntry(), ORGA))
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

        assertThatThrownBy(() -> service.rate(due.getId(), xp(1, 1), null, TEXT, null, ORGA))
                .isInstanceOfSatisfying(InvalidDecisionPointException.class, error -> assertThat(
                        error.violationCodes()).containsExactly(Violation.of("factions", Violation.UNKNOWN_FACTION, BETA)));
        Map<String, Integer> all = new HashMap<>(xp(1, 1));
        all.put("syn-gone", 1);
        assertThatThrownBy(() -> service.rate(other.getId(), all, null, TEXT, null, ORGA))
                .isInstanceOf(InvalidDecisionPointException.class);
        assertThat(accounts.entries).isEmpty();
    }

    @Test
    void aRatingOfAnUnseenStateOrADeletedPointIsRefused() {
        DecisionPoint due = due();
        DecisionPoint deleted = points.put(stored(NOW).delete(CLOCK));

        assertThatThrownBy(() -> service.rate(due.getId(), xp(1, 1), xp(1, 1), TEXT, null, ORGA))
                .isInstanceOf(ConcurrentChangeException.class);
        assertThatThrownBy(() -> service.rate(deleted.getId(), xp(1, 1), null, TEXT, null, ORGA))
                .isInstanceOf(DecisionPointNotFoundException.class);
        assertThat(accounts.entries).isEmpty();
    }

    @Test
    void onlyOrgaAndAdminRate() {
        DecisionPoint due = due();

        for (OperativeCaller caller : List.of(JUDGE, COMMANDER, HANDLER, ANONYMOUS)) {
            assertThatThrownBy(() -> service.rate(due.getId(), xp(1, 1), null, TEXT, null, caller))
                    .as(caller.name()).isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThat(accounts.entries).isEmpty();
    }

    @Test
    void theServiceRequiresAllCollaborators() {
        DecisionPointPolicy policy = new DecisionPointPolicy();

        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(null, factions, accounts, CATALOG,
                policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, null, accounts, CATALOG,
                policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, null, CATALOG,
                policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, accounts, null,
                policy, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, accounts, CATALOG,
                null, events, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, accounts, CATALOG,
                policy, null, CLOCK, () -> Campaign.START));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointService(points, factions, accounts, CATALOG,
                policy, events, null, () -> Campaign.START));
    }

    // ---- domain events (ADR-053): no use case skips its event ----

    @Test
    void createPublishesACreatedEvent() {
        DecisionPoint created = service.create(draft(), " SYN entry ", ORGA);

        DecisionPointEvent event = EventAsserts.assertEvent(events.single(DecisionPointEvent.class),
                DcisChange.CREATED, ORGA_ID, " SYN entry ",
                HistoryEntries.change(ownerOf(created), HistoryAction.CREATED));
        assertThat(event.point()).isEqualTo(created);
    }

    @Test
    void updatePublishesAnUpdatedEvent() {
        DecisionPoint stored = points.put(stored(NOW.plusDays(30)));

        DecisionPoint result = service.update(stored.getId(), draft().toBuilder().version(0).name("SYN Changed")
                .build(), null, null, ADMIN);

        DecisionPointEvent event = EventAsserts.assertEvent(events.single(DecisionPointEvent.class),
                DcisChange.UPDATED, ServiceFixtures.ADMIN_ID, null,
                HistoryEntries.change(ownerOf(result), HistoryAction.MODIFIED));
        assertThat(event.point()).isEqualTo(result);
    }

    @Test
    void deletePublishesADeletedEventAndRestorePublishesAnUpdatedEvent() {
        DecisionPoint stored = points.put(stored(NOW));

        service.delete(stored.getId(), ORGA);

        DecisionPointEvent deleted = EventAsserts.assertEvent(events.single(DecisionPointEvent.class),
                DcisChange.DELETED, ORGA_ID, null,
                HistoryEntries.change(ownerOf(stored), HistoryAction.DELETED));
        assertThat(deleted.point().isDeleted()).isTrue();

        service.restore(stored.getId(), ADMIN);

        assertThat(events.history(DecisionPointEvent.class)).hasSize(2);
        DecisionPointEvent restored = EventAsserts.assertEvent(events.history(DecisionPointEvent.class).getLast(),
                DcisChange.UPDATED, ServiceFixtures.ADMIN_ID, null,
                HistoryEntries.change(ownerOf(stored), HistoryAction.RESTORED));
        assertThat(restored.point().isDeleted()).isFalse();
    }

    @Test
    void deleteAndRestoreOfUnchangedDecisionPointsPublishNoEvent() {
        DecisionPoint deleted = points.put(stored(NOW).delete(CLOCK));
        DecisionPoint active = points.put(stored(NOW));

        service.delete(deleted.getId(), ORGA);
        service.delete(UUID.randomUUID(), ORGA);
        service.restore(active.getId(), ORGA);

        assertThat(events.all).isEmpty();
    }

    @Test
    void theRatingPublishesARatedEventWithTheEntriesOfTheFactionsFirstAndThenTheDecisionPoint() {
        DecisionPoint due = due();
        accounts.put(BETA_ID, BETA, 10);

        DecisionPoint result = service.rate(due.getId(), xp(3, 5), null, TEXT, " SYN text ", ORGA);

        DecisionPointEvent event = EventAsserts.assertEvent(events.single(DecisionPointEvent.class),
                DcisChange.RATED, ORGA_ID, " SYN text ",
                HistoryEntries.text(HistoryOwnerType.FACTION, ALPHA_ID, "history.faction.xp-booked", false,
                        "3", due.getId(), "3"),
                HistoryEntries.text(HistoryOwnerType.FACTION, BETA_ID, "history.faction.xp-booked", false,
                        "5", due.getId(), "15"),
                HistoryEntries.text(HistoryOwnerType.DECISION_POINT, due.getId(), "history.decision-point.rated",
                        true));
        assertThat(event.point()).isEqualTo(result);
        assertThat(event.point().isRated()).isTrue();
        // The text of the user replaces only the entry of the decision point.
        assertThat(points.entries).extracting(HistoryEntry::getData).containsExactly("SYN text");
        assertThat(accounts.entries).extracting(HistoryEntry::getData).containsExactly(
                "Booked 3 XP for world history " + due.getId() + ", balance 3",
                "Booked 5 XP for world history " + due.getId() + ", balance 15");
    }

    @Test
    void theRatingPublishesEachChangedXpAccountAsBookedWithoutHistoryEntries() {
        DecisionPoint due = due();
        accounts.put(BETA_ID, BETA, 10);

        service.rate(due.getId(), xp(3, 5), null, TEXT, " SYN text ", ORGA);

        assertThat(events.history(FactionXpEvent.class)).hasSize(2).allSatisfy(event -> {
            assertThat(event.change()).isEqualTo(DcisChange.BOOKED);
            assertThat(event.history().actor()).isEqualTo(ORGA_ID);
            assertThat(event.history().text()).isNull();
            assertThat(event.history().entries()).isEmpty();
        }).extracting(event -> event.account().getSlug(), event -> event.account().getFaction(),
                event -> event.account().getBalance())
                .containsExactly(tuple(ALPHA, ALPHA_ID, 3), tuple(BETA, BETA_ID, 15));

        service.rate(due.getId(), xp(3, 6), xp(3, 5), TEXT, null, ORGA);

        assertThat(events.history(FactionXpEvent.class)).as("an unchanged award books nothing").hasSize(3).last()
                .satisfies(event -> {
                    assertThat(event.account().getSlug()).isEqualTo(BETA);
                    assertThat(event.account().getBalance()).isEqualTo(16);
                });
    }

    @Test
    void aNewRatingPublishesARatedEventWithTheChangedRatingKey() {
        DecisionPoint due = due();
        service.rate(due.getId(), xp(3, 5), null, TEXT, null, ORGA);

        service.rate(due.getId(), xp(1, 5), xp(3, 5), TEXT, null, ADMIN);

        assertThat(events.history(DecisionPointEvent.class)).hasSize(2);
        DecisionPointEvent second = events.history(DecisionPointEvent.class).getLast();
        assertThat(second.change()).isEqualTo(DcisChange.RATED);
        assertThat(second.history().actor()).isEqualTo(ServiceFixtures.ADMIN_ID);
        assertThat(second.history().entries()).last().isEqualTo(HistoryEntries.text(HistoryOwnerType.DECISION_POINT,
                due.getId(), "history.decision-point.rerated", true));
        assertThat(points.entries.getLast().getData()).isEqualTo("Changed the rating of world history");
    }

    @Test
    void aRefusedRatingPublishesNoEvent() {
        DecisionPoint open = points.put(stored(NOW.plusDays(5)));

        assertThatThrownBy(() -> service.rate(open.getId(), xp(1, 1), null, TEXT, null, HANDLER))
                .isInstanceOf(OperativeAccessDeniedException.class);

        assertThat(events.all).isEmpty();
    }

    private static HistoryOwner ownerOf(final DecisionPoint point) {
        return new HistoryOwner(HistoryOwnerType.DECISION_POINT, point.getId(), null);
    }
}
