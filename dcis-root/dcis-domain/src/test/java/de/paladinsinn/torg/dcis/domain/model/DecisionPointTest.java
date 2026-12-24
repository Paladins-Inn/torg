/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class DecisionPointTest {
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    static DecisionPoint draft() {
        return DecisionPoint.builder()
                .name("SYN Decision")
                .shortDescription("Synthetic short description.")
                .longText("Synthetic world history.")
                .earliestStart(NOW.minusDays(30))
                .target(NOW.plusDays(30))
                .faction("syn-alpha")
                .faction("syn-beta")
                .build();
    }

    private static Clock at(final OffsetDateTime time) {
        return Clock.fixed(time.toInstant(), ZoneOffset.UTC);
    }

    @Test
    void aNewDecisionPointGetsAnIdTimestampsAndNoRating() {
        DecisionPoint rated = draft().toBuilder().id(UUID.randomUUID()).version(3).rated(NOW)
                .award(new FactionAward("syn-alpha", 3, 3)).deleted(NOW).build();

        DecisionPoint result = rated.asNew(CLOCK);

        assertThat(result.getId()).isNotNull().isNotEqualTo(rated.getId());
        assertThat(result.getVersion()).isNull();
        assertThat(result.getCreated()).isEqualTo(NOW);
        assertThat(result.getModified()).isEqualTo(NOW);
        assertThat(result.isDeleted()).isFalse();
        assertThat(result.isRated()).isFalse();
        assertThat(result.getAwards()).isEmpty();
        assertThat(result.toString()).contains("SYN Decision").contains("syn-alpha");
    }

    @Test
    void aChangeTakesTheEditableDataAndKeepsTheRating() {
        UUID image = UUID.randomUUID();
        DecisionPoint stored = draft().asNew(CLOCK).toBuilder().version(2).rated(NOW)
                .award(new FactionAward("syn-alpha", 1, 1)).build();
        DecisionPoint changes = DecisionPoint.builder()
                .name("SYN Changed").shortDescription("Changed.").longText("Changed history.").image(image)
                .earliestStart(NOW.minusDays(1)).target(NOW.plusDays(1)).faction("syn-gamma").build();
        Clock later = at(NOW.plusHours(1));

        DecisionPoint result = stored.withDetailsOf(changes, later);

        assertThat(result.getId()).isEqualTo(stored.getId());
        assertThat(result.getVersion()).isEqualTo(2);
        assertThat(result.getName()).isEqualTo("SYN Changed");
        assertThat(result.getShortDescription()).isEqualTo("Changed.");
        assertThat(result.getLongText()).isEqualTo("Changed history.");
        assertThat(result.getImage()).isEqualTo(image);
        assertThat(result.getEarliestStart()).isEqualTo(NOW.minusDays(1));
        assertThat(result.getTarget()).isEqualTo(NOW.plusDays(1));
        assertThat(result.getFactions()).containsExactly("syn-gamma");
        assertThat(result.getRated()).isEqualTo(NOW);
        assertThat(result.getAwards()).hasSize(1);
        assertThat(result.getModified()).isEqualTo(NOW.plusHours(1));
        assertThat(result.getCreated()).isEqualTo(NOW);
    }

    @Test
    void aRatingReplacesTheAwardsAndSetsTheTimeOfTheRating() {
        DecisionPoint first = draft().asNew(CLOCK).withRating(
                List.of(new FactionAward("syn-alpha", 3, 3), new FactionAward("syn-beta", 5, 7)), CLOCK);
        Clock later = at(NOW.plusDays(2));

        DecisionPoint second = first.withRating(List.of(new FactionAward("syn-alpha", 4, 4)), later);

        assertThat(first.isRated()).isTrue();
        assertThat(first.getRated()).isEqualTo(NOW);
        assertThat(first.award("syn-beta")).contains(new FactionAward("syn-beta", 5, 7));
        assertThat(second.getRated()).isEqualTo(NOW.plusDays(2));
        assertThat(second.getModified()).isEqualTo(NOW.plusDays(2));
        assertThat(second.getAwards()).containsExactly(new FactionAward("syn-alpha", 4, 4));
        assertThat(second.award("syn-beta")).isEmpty();
    }

    @Test
    void theStateFollowsFromTheClockAndTheRating() {
        DecisionPoint point = draft().asNew(CLOCK);

        assertThat(point.state(CLOCK)).isEqualTo(DecisionPointState.OPEN);
        assertThat(point.hasReachedTarget(CLOCK)).isFalse();
        // at the target time exactly, the point is due
        assertThat(point.state(at(point.getTarget()))).isEqualTo(DecisionPointState.DUE);
        assertThat(point.state(at(point.getTarget().minusSeconds(1)))).isEqualTo(DecisionPointState.OPEN);
        assertThat(point.state(at(point.getTarget().plusDays(1)))).isEqualTo(DecisionPointState.DUE);
        assertThat(point.withRating(List.of(), CLOCK).state(CLOCK)).isEqualTo(DecisionPointState.RATED);
        assertThat(DecisionPoint.builder().build().hasReachedTarget(CLOCK)).isFalse();
    }

    @Test
    void onlyARatedAndActivePointIsPublic() {
        DecisionPoint point = draft().asNew(CLOCK);
        DecisionPoint rated = point.withRating(List.of(), CLOCK);

        assertThat(point.isPublic()).isFalse();
        assertThat(rated.isPublic()).isTrue();
        assertThat(rated.delete(CLOCK).isPublic()).isFalse();
    }

    @Test
    void theWindowIncludesBothLimits() {
        DecisionPoint point = draft();

        assertThat(point.covers(point.getEarliestStart())).isTrue();
        assertThat(point.covers(point.getTarget())).isTrue();
        assertThat(point.covers(NOW)).isTrue();
        assertThat(point.covers(point.getEarliestStart().minusSeconds(1))).isFalse();
        assertThat(point.covers(point.getTarget().plusSeconds(1))).isFalse();
        assertThat(point.covers(null)).isFalse();
        assertThat(point.toBuilder().earliestStart(null).build().covers(NOW)).isFalse();
        assertThat(point.toBuilder().target(null).build().covers(NOW)).isFalse();
    }

    @Test
    void aPointSpansItsFactions() {
        DecisionPoint point = draft();

        assertThat(point.isAssignedTo("syn-alpha")).isTrue();
        assertThat(point.isAssignedTo("syn-gamma")).isFalse();
        assertThat(point.isAssignedTo(null)).isFalse();
        assertThat(point.getFactions()).isEqualTo(Set.of("syn-alpha", "syn-beta"));
    }

    @Test
    void deleteAndRestoreKeepTheRating() {
        DecisionPoint rated = draft().asNew(CLOCK).withRating(List.of(new FactionAward("syn-alpha", 2, 2)), CLOCK);
        Clock later = at(NOW.plusDays(1));

        DecisionPoint deleted = rated.delete(later);
        DecisionPoint restored = deleted.restore(at(NOW.plusDays(2)));

        assertThat(deleted.isDeleted()).isTrue();
        assertThat(deleted.getDeleted()).isEqualTo(NOW.plusDays(1));
        assertThat(deleted.isRated()).isTrue();
        assertThat(restored.isDeleted()).isFalse();
        assertThat(restored.getModified()).isEqualTo(NOW.plusDays(2));
        assertThat(restored.getAwards()).hasSize(1);
        assertThat(rated).isEqualTo(restored).hasSameHashCodeAs(restored);
    }

    @Test
    void theStatesAndOutcomesHaveSlugs() {
        assertThat(DecisionPointState.DUE.getSlug()).isEqualTo("due");
        assertThat(DecisionPointState.fromSlug("rated")).isEqualTo(DecisionPointState.RATED);
        assertThatIllegalArgumentException().isThrownBy(() -> DecisionPointState.fromSlug("RATED"));
        assertThat(CampaignOutcome.OUTSTANDING.getSlug()).isEqualTo("outstanding");
        assertThat(CampaignOutcome.fromSlug("failed")).isEqualTo(CampaignOutcome.FAILED);
        assertThatIllegalArgumentException().isThrownBy(() -> CampaignOutcome.fromSlug("lost"));
    }

    @Test
    void debriefsAndReportsShareTheScaleOfOutcomes() {
        for (DebriefSuccess success : DebriefSuccess.values()) {
            assertThat(CampaignOutcome.of(success).name()).isEqualTo(success.name());
        }
        for (ReportSuccess success : ReportSuccess.values()) {
            assertThat(CampaignOutcome.of(success).name()).isEqualTo(success.name());
        }
    }

    @Test
    void anAwardNeedsAFaction() {
        assertThatNullPointerException().isThrownBy(() -> new FactionAward(null, 1, 1));
        assertThat(new FactionAward("syn-alpha", 1, 2).balanceAfter()).isEqualTo(2);
    }

    @Test
    void theNewViolationCodesHaveEnglishMessages() {
        assertThat(Violation.of("target", Violation.TIME_ORDER, "earliestStart").message())
                .isEqualTo("target: The time must lie after earliestStart.");
        assertThat(Violation.of("target", Violation.NOT_IN_FUTURE).message()).contains("future");
        assertThat(Violation.of("target", Violation.DECISION_POINT_NOT_DUE).message()).contains("not been reached");
        assertThat(Violation.of("xp", Violation.FACTION_NOT_IN_DECISION_POINT, "syn-gamma").message())
                .contains("syn-gamma");
        assertThat(Violation.of("factions", Violation.DECISION_POINT_RATED).message()).contains("rated");
        assertThat(HistoryOwnerType.DECISION_POINT.getSlug()).isEqualTo("decision-point");
    }
}
