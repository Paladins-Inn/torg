/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.domain.model.DecisionPointTest.CLOCK;
import static de.paladinsinn.torg.dcis.domain.model.DecisionPointTest.NOW;
import static de.paladinsinn.torg.dcis.domain.model.DecisionPointTest.draft;
import static org.assertj.core.api.Assertions.assertThat;

class DecisionPointPolicyTest {
    private final DecisionPointPolicy policy = new DecisionPointPolicy();

    @Test
    void aCompleteDraftIsValid() {
        assertThat(policy.violationsOf(draft())).isEmpty();
        assertThat(policy.violationsOfNew(draft(), CLOCK)).isEmpty();
        // the long text is optional until the rating
        assertThat(policy.violationsOf(draft().toBuilder().longText(null).build())).isEmpty();
        assertThat(policy.violationsOf(draft().toBuilder().longText(" ").build())).isEmpty();
    }

    @Test
    void mandatoryFieldsAreReported() {
        DecisionPoint empty = DecisionPoint.builder().name(" ").build();

        assertThat(policy.violationsOf(empty)).containsExactly(
                Violation.of("name", Violation.REQUIRED),
                Violation.of("shortDescription", Violation.REQUIRED),
                Violation.of("earliestStart", Violation.REQUIRED),
                Violation.of("target", Violation.REQUIRED),
                Violation.of("factions", Violation.REQUIRED));
        // a target without a start is no order violation
        assertThat(policy.violationsOf(draft().toBuilder().earliestStart(null).build()))
                .containsExactly(Violation.of("earliestStart", Violation.REQUIRED));
    }

    @Test
    void lengthsAreLimited() {
        DecisionPoint tooLong = draft().toBuilder()
                .name("n".repeat(DecisionPointPolicy.NAME_MAX_LENGTH + 1))
                .shortDescription("s".repeat(DecisionPointPolicy.SHORT_DESCRIPTION_MAX_LENGTH + 1))
                .longText("l".repeat(DecisionPointPolicy.LONG_TEXT_MAX_LENGTH + 1))
                .build();
        DecisionPoint longest = draft().toBuilder()
                .name("n".repeat(DecisionPointPolicy.NAME_MAX_LENGTH))
                .shortDescription("s".repeat(DecisionPointPolicy.SHORT_DESCRIPTION_MAX_LENGTH))
                .longText("l".repeat(DecisionPointPolicy.LONG_TEXT_MAX_LENGTH))
                .build();

        assertThat(policy.violationsOf(tooLong)).containsExactly(
                Violation.of("name", Violation.LENGTH, 1, DecisionPointPolicy.NAME_MAX_LENGTH),
                Violation.of("shortDescription", Violation.LENGTH, 1, DecisionPointPolicy.SHORT_DESCRIPTION_MAX_LENGTH),
                Violation.of("longText", Violation.LENGTH, 0, DecisionPointPolicy.LONG_TEXT_MAX_LENGTH));
        assertThat(policy.violationsOf(longest)).isEmpty();
    }

    @Test
    void theTargetLiesAfterTheEarliestStart() {
        assertThat(policy.violationsOf(draft().toBuilder().target(NOW.minusDays(30)).build()))
                .containsExactly(Violation.of("target", Violation.TIME_ORDER, "earliestStart"));
        assertThat(policy.violationsOf(draft().toBuilder().target(NOW.minusDays(31)).build()))
                .containsExactly(Violation.of("target", Violation.TIME_ORDER, "earliestStart"));
        assertThat(policy.violationsOf(draft().toBuilder().target(NOW.minusDays(30).plusSeconds(1)).build()))
                .isEmpty();
    }

    @Test
    void factionsAreSlugs() {
        assertThat(policy.violationsOf(draft().toBuilder().faction("Not A Slug").build()))
                .containsExactly(Violation.of("factions", Violation.PATTERN, FactionSlug.PATTERN));
    }

    @Test
    void aNewPointHasATargetInTheFuture() {
        assertThat(policy.violationsOfNew(draft().toBuilder().target(NOW).build(), CLOCK))
                .containsExactly(Violation.of("target", Violation.NOT_IN_FUTURE));
        assertThat(policy.violationsOfNew(draft().toBuilder().target(NOW.plusSeconds(1)).build(), CLOCK)).isEmpty();
        assertThat(policy.violationsOfNew(draft().toBuilder().target(null).build(), CLOCK))
                .containsExactly(Violation.of("target", Violation.REQUIRED));
        // a change may keep a target in the past
        assertThat(policy.violationsOfChange(draft(), draft().toBuilder().target(NOW.minusDays(1)).build())).isEmpty();
    }

    @Test
    void theFactionsOfARatedPointStay() {
        DecisionPoint unrated = draft();
        DecisionPoint rated = draft().withRating(List.of(), CLOCK);
        DecisionPoint otherFactions = draft().toBuilder().clearFactions().faction("syn-alpha").build();

        assertThat(policy.violationsOfChange(unrated, otherFactions)).isEmpty();
        assertThat(policy.violationsOfChange(rated, otherFactions))
                .containsExactly(Violation.of("factions", Violation.DECISION_POINT_RATED));
        assertThat(policy.violationsOfChange(rated, draft().toBuilder().name("SYN Other").build())).isEmpty();
    }

    @Test
    void aValidRatingGivesXpToEveryFactionOfADuePoint() {
        DecisionPoint due = draft().toBuilder().target(NOW).build();

        assertThat(policy.violationsOfRating(due, Map.of("syn-alpha", 0, "syn-beta", DecisionPointPolicy.MAX_XP),
                CLOCK)).isEmpty();
    }

    @Test
    void theFirstRatingNeedsTheTargetTime() {
        DecisionPoint open = draft();
        Map<String, Integer> xp = Map.of("syn-alpha", 1, "syn-beta", 2);

        assertThat(policy.violationsOfRating(open, xp, CLOCK))
                .containsExactly(Violation.of("target", Violation.DECISION_POINT_NOT_DUE));
        // a rated point may be rated again before its target time
        assertThat(policy.violationsOfRating(open.withRating(List.of(), CLOCK), xp, CLOCK)).isEmpty();
    }

    @Test
    void aRatingNeedsTheWorldHistory() {
        DecisionPoint due = draft().toBuilder().target(NOW).longText(" ").build();

        assertThat(policy.violationsOfRating(due, Map.of("syn-alpha", 1, "syn-beta", 2), CLOCK))
                .containsExactly(Violation.of("longText", Violation.REQUIRED));
        assertThat(policy.violationsOfRating(due.toBuilder().longText(null).build(),
                Map.of("syn-alpha", 1, "syn-beta", 2), CLOCK))
                .containsExactly(Violation.of("longText", Violation.REQUIRED));
    }

    @Test
    void theXpOfARatingAreCompleteInRangeAndInScope() {
        DecisionPoint due = draft().toBuilder().target(NOW).build();
        Map<String, Integer> xp = new HashMap<>();
        xp.put("syn-alpha", null);
        xp.put("syn-gamma", 1);
        xp.put("syn-delta", 1);
        xp.put(null, 1);

        assertThat(policy.violationsOfRating(due, xp, CLOCK)).containsExactly(
                Violation.of("xp.syn-alpha", Violation.REQUIRED),
                Violation.of("xp.syn-beta", Violation.REQUIRED),
                Violation.of("xp", Violation.FACTION_NOT_IN_DECISION_POINT, "syn-delta"),
                Violation.of("xp", Violation.FACTION_NOT_IN_DECISION_POINT, "syn-gamma"));
        assertThat(policy.violationsOfRating(due, Map.of("syn-alpha", -1, "syn-beta",
                DecisionPointPolicy.MAX_XP + 1), CLOCK)).containsExactly(
                Violation.of("xp.syn-alpha", Violation.RANGE, 0, DecisionPointPolicy.MAX_XP),
                Violation.of("xp.syn-beta", Violation.RANGE, 0, DecisionPointPolicy.MAX_XP));
    }

    @Test
    void anXpAccountBooksAndSetsItsBalance() {
        UUID faction = UUID.randomUUID();
        FactionXp empty = FactionXp.empty(faction, "syn-alpha");
        Clock later = Clock.fixed(NOW.plusDays(1).toInstant(), ZoneOffset.UTC);

        FactionXp booked = empty.book(5, CLOCK).book(-2, later);
        FactionXp set = booked.withBalance(42, CLOCK);

        assertThat(empty.getBalance()).isZero();
        assertThat(empty.getVersion()).isNull();
        assertThat(empty.getModified()).isNull();
        assertThat(booked.getBalance()).isEqualTo(3);
        assertThat(booked.getModified()).isEqualTo(NOW.plusDays(1));
        assertThat(set.getBalance()).isEqualTo(42);
        assertThat(set.getSlug()).isEqualTo("syn-alpha");
        assertThat(set).isEqualTo(empty).hasSameHashCodeAs(empty);
        assertThat(set.toString()).contains("syn-alpha").contains("42");
        org.assertj.core.api.Assertions.assertThatNullPointerException()
                .isThrownBy(() -> FactionXp.empty(null, "syn-alpha"));
    }

    @Test
    void aBalanceNeverBecomesNegative() {
        FactionXp account = FactionXp.empty(java.util.UUID.fromString("00000000-0000-4000-8000-0000000000f1"),
                "syn-alpha").withBalance(3, CLOCK);

        assertThat(account.canBook(-3)).isTrue();
        assertThat(account.canBook(-4)).isFalse();
        assertThat(account.canBook(Integer.MAX_VALUE)).isTrue();
        assertThat(FactionXp.empty(java.util.UUID.fromString("00000000-0000-4000-8000-0000000000f1"), "syn-alpha")
                .withBalance(Integer.MIN_VALUE + 1, CLOCK).canBook(Integer.MIN_VALUE)).isFalse();
        assertThat(Violation.of("xp.syn-alpha", Violation.XP_NEGATIVE, "syn-alpha").message())
                .isEqualTo("xp.syn-alpha: The rating would make the XP balance of the faction syn-alpha negative.");
    }
}
