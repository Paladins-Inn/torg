/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.CampaignOutcome;
import de.paladinsinn.torg.dcis.domain.model.DebriefSuccess;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.ReportSuccess;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * The driving port types of the decision points (ADR-062): the visibility rule per role, the evaluation numbers, the
 * filters, and the exceptions.
 */
class DecisionPointPortsTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private static final OperativeCaller ORGA = new OperativeCaller("o", Set.of("ORGA"));
    private static final OperativeCaller ADMIN = new OperativeCaller("a", Set.of("ADMIN"));
    private static final OperativeCaller JUDGE = new OperativeCaller("j", Set.of("JUDGE"));
    private static final OperativeCaller COMMANDER = new OperativeCaller("c", Set.of("COMMANDER", "HANDLER"));
    private static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();

    @Test
    void orgaAndAdminManageJudgeReadsAllAndOthersSeeRatedPointsOnly() {
        DecisionPoint unrated = DecisionPoint.builder().id(UUID.randomUUID()).build();
        DecisionPoint rated = unrated.withRating(List.of(), CLOCK);
        DecisionPoint deleted = rated.delete(CLOCK);

        assertThat(List.of(ORGA, ADMIN)).allMatch(DecisionPointVisibility::canManage);
        assertThat(List.of(JUDGE, COMMANDER, ANONYMOUS)).noneMatch(DecisionPointVisibility::canManage);
        assertThat(List.of(ORGA, ADMIN, JUDGE)).allMatch(DecisionPointVisibility::canReadAll)
                .allMatch(DecisionPointVisibility::canSeeAssignments)
                .allMatch(DecisionPointVisibility::canSeeUnpublishedMissions)
                .allMatch(DecisionPointVisibility::canChangeXp)
                .allMatch(caller -> DecisionPointVisibility.canRead(unrated, caller))
                .allMatch(caller -> DecisionPointVisibility.canRead(deleted, caller));
        assertThat(List.of(COMMANDER, ANONYMOUS)).noneMatch(DecisionPointVisibility::canReadAll)
                .noneMatch(DecisionPointVisibility::canSeeAssignments)
                .noneMatch(DecisionPointVisibility::canSeeUnpublishedMissions)
                .noneMatch(DecisionPointVisibility::canChangeXp)
                .noneMatch(caller -> DecisionPointVisibility.canRead(unrated, caller))
                .noneMatch(caller -> DecisionPointVisibility.canRead(deleted, caller))
                .allMatch(caller -> DecisionPointVisibility.canRead(rated, caller));
    }

    @Test
    void theEvaluationCountsEveryLevelAndHasTotals() {
        DecisionPointEvaluation evaluation = new DecisionPointEvaluation(
                Map.of(DebriefSuccess.SUCCESS, 2L, DebriefSuccess.OUTSTANDING, 1L), 4,
                Map.of(ReportSuccess.FAILED, 3L, ReportSuccess.GOOD, 2L));

        assertThat(evaluation.debriefs()).containsOnlyKeys(DebriefSuccess.values())
                .containsEntry(DebriefSuccess.GOOD, 0L).containsEntry(DebriefSuccess.SUCCESS, 2L);
        assertThat(evaluation.reports()).containsOnlyKeys(ReportSuccess.values())
                .containsEntry(ReportSuccess.OUTSTANDING, 0L);
        assertThat(evaluation.debriefTotal()).isEqualTo(3);
        assertThat(evaluation.missionTotal()).isEqualTo(7);
        assertThat(evaluation.reportTotal()).isEqualTo(5);
        DecisionPointEvaluation empty = DecisionPointEvaluation.empty();
        assertThat(empty.missionTotal()).isZero();
        assertThat(empty.reportTotal()).isZero();
        assertThat(new DecisionPointEvaluation(null, 1, null).missionTotal()).isEqualTo(1);
    }

    @Test
    void sourcesHaveSlugsAndFiltersHaveDefaults() {
        assertThat(OutcomeSource.MISSION.getSlug()).isEqualTo("mission");
        assertThat(OutcomeSource.fromSlug("report")).isEqualTo(OutcomeSource.REPORT);
        assertThatIllegalArgumentException().isThrownBy(() -> OutcomeSource.fromSlug("note"));
        assertThat(OutcomeFilter.all()).isEqualTo(new OutcomeFilter(null, null, null));
        assertThat(DecisionPointFilter.all()).isEqualTo(new DecisionPointFilter(null, null, null, false));
        OutcomeRow row = new OutcomeRow(OutcomeSource.REPORT, UUID.randomUUID(), UUID.randomUUID(), null, "SYN",
                "syn-alpha", OffsetDateTime.now(CLOCK), CampaignOutcome.FAILED);
        assertThat(new OutcomeOperative(UUID.randomUUID(), "SYN Operative", "syn-alpha", null, row).row()).isEqualTo(row);
    }

    @Test
    void theExceptionsCarryTheirData() {
        UUID id = UUID.randomUUID();

        assertThat(new DecisionPointNotFoundException(id).getId()).isEqualTo(id);
        assertThat(new DecisionPointNotFoundException(id).getMessage()).contains(id.toString());
        InvalidDecisionPointException invalid = new InvalidDecisionPointException(
                List.of(Violation.of("name", Violation.REQUIRED)));
        assertThat(invalid.violationCodes()).containsExactly(Violation.of("name", Violation.REQUIRED));
        assertThat(invalid.getViolations()).containsExactly("name must not be null.");
    }
}
