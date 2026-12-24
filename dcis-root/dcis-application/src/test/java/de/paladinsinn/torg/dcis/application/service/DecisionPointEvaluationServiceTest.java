/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluation;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointAssignmentPort;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointScope;
import de.paladinsinn.torg.dcis.domain.model.DebriefSuccess;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static de.paladinsinn.torg.dcis.application.service.DecisionPointFixtures.stored;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ANONYMOUS;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Who reads the computed assignment and the evaluation of a decision point (ADR-062): the decision point decides
 * first (an unrated or deleted point looks missing), then the role decides the lists. The persistence is a stub; the
 * queries themselves are tested against PostgreSQL in {@code DecisionPointAssignmentIT}.
 */
class DecisionPointEvaluationServiceTest {
    private static final OperativeCaller HANDLER = new OperativeCaller("test-handler", Set.of("HANDLER"),
            UUID.fromString("00000000-0000-4000-8000-000000000a08"));
    private static final PageRequest PAGE = new PageRequest(0, 10);
    private static final Page<?> EMPTY = new Page<>(List.of(), 0, 10, 0);

    private DecisionPointFixtures.Points points;
    private DecisionPointAssignmentPort assignments;
    private DecisionPointEvaluationService service;
    private DecisionPoint unrated;
    private DecisionPoint rated;
    private DecisionPoint deleted;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        points = new DecisionPointFixtures.Points();
        assignments = mock(DecisionPointAssignmentPort.class);
        service = new DecisionPointEvaluationService(points, assignments);
        unrated = points.put(stored(NOW));
        rated = points.put(stored(NOW).withRating(List.of(), CLOCK));
        deleted = points.put(stored(NOW).withRating(List.of(), CLOCK).delete(CLOCK));
        when(assignments.missions(any(), anyBoolean(), any())).thenReturn((Page) EMPTY);
        when(assignments.reports(any(), any())).thenReturn((Page) EMPTY);
        when(assignments.notes(any(), any())).thenReturn((Page) EMPTY);
        when(assignments.outcomes(any(), any(), any())).thenReturn((Page) EMPTY);
        when(assignments.operatives(any(), any(), any())).thenReturn((Page) EMPTY);
        when(assignments.evaluation(any())).thenReturn(
                new DecisionPointEvaluation(Map.of(DebriefSuccess.GOOD, 2L), 1, Map.of()));
    }

    @Test
    void theScopeIsTheWindowAndTheFactionsOfThePoint() {
        service.evaluation(rated.getId(), ANONYMOUS);

        verify(assignments).evaluation(new DecisionPointScope(rated.getEarliestStart(), rated.getTarget(),
                Set.of(ALPHA, BETA)));
    }

    @Test
    void everybodyReadsTheEvaluationOfARatedPoint() {
        for (OperativeCaller caller : List.of(ANONYMOUS, HANDLER, COMMANDER, JUDGE, ORGA, ADMIN)) {
            DecisionPointEvaluation result = service.evaluation(rated.getId(), caller);
            assertThat(result.debriefTotal()).as(caller.name()).isEqualTo(2);
            assertThat(result.missionTotal()).isEqualTo(3);
        }
    }

    @Test
    void anUnratedOrDeletedPointLooksMissingToTheCallersWhoDoNotReadAll() {
        for (OperativeCaller caller : List.of(ANONYMOUS, HANDLER, COMMANDER)) {
            for (UUID id : List.of(unrated.getId(), deleted.getId(), UUID.randomUUID())) {
                assertThatThrownBy(() -> service.evaluation(id, caller)).isInstanceOf(
                        DecisionPointNotFoundException.class);
                assertThatThrownBy(() -> service.missions(id, PAGE, caller)).isInstanceOf(
                        DecisionPointNotFoundException.class);
                // the missing point answers before the missing right
                assertThatThrownBy(() -> service.reports(id, PAGE, caller)).isInstanceOf(
                        DecisionPointNotFoundException.class);
            }
        }
        for (OperativeCaller caller : List.of(JUDGE, ORGA, ADMIN)) {
            assertThat(service.evaluation(unrated.getId(), caller)).isNotNull();
            assertThat(service.evaluation(deleted.getId(), caller)).isNotNull();
        }
        assertThatThrownBy(() -> service.evaluation(UUID.randomUUID(), JUDGE))
                .isInstanceOf(DecisionPointNotFoundException.class);
    }

    @Test
    void unpublishedMissionsAreForOrgaAdminAndJudgeOnly() {
        for (OperativeCaller caller : List.of(ANONYMOUS, HANDLER, COMMANDER)) {
            service.missions(rated.getId(), PAGE, caller);
        }
        verify(assignments, org.mockito.Mockito.times(3)).missions(any(), eq(true), eq(PAGE));
        for (OperativeCaller caller : List.of(JUDGE, ORGA, ADMIN)) {
            service.missions(unrated.getId(), PAGE, caller);
        }
        verify(assignments, org.mockito.Mockito.times(3)).missions(any(), eq(false), eq(PAGE));
    }

    @Test
    void theListsOfReportsRowsOperativesAndNotesAreForOrgaAdminAndJudgeOnly() {
        List<Consumer<OperativeCaller>> lists = List.of(
                caller -> service.reports(rated.getId(), PAGE, caller),
                caller -> service.notes(rated.getId(), PAGE, caller),
                caller -> service.outcomes(rated.getId(), OutcomeFilter.all(), PAGE, caller),
                caller -> service.operatives(rated.getId(), OutcomeFilter.all(), PAGE, caller));

        for (Consumer<OperativeCaller> list : lists) {
            for (OperativeCaller caller : List.of(ANONYMOUS, HANDLER, COMMANDER)) {
                assertThatThrownBy(() -> list.accept(caller)).isInstanceOf(OperativeAccessDeniedException.class);
            }
        }
        verify(assignments, never()).reports(any(), any());
        verify(assignments, never()).notes(any(), any());

        for (Consumer<OperativeCaller> list : lists) {
            for (OperativeCaller caller : List.of(JUDGE, ORGA, ADMIN)) {
                list.accept(caller);
            }
        }
        verify(assignments, org.mockito.Mockito.times(3)).reports(any(), eq(PAGE));
        verify(assignments, org.mockito.Mockito.times(3)).notes(any(), eq(PAGE));
        verify(assignments, org.mockito.Mockito.times(3)).outcomes(any(), eq(OutcomeFilter.all()), eq(PAGE));
        verify(assignments, org.mockito.Mockito.times(3)).operatives(any(), eq(OutcomeFilter.all()), eq(PAGE));
    }

    @Test
    void nothingIsQueriedForAMissingPoint() {
        DecisionPointAssignmentPort untouched = mock(DecisionPointAssignmentPort.class);
        DecisionPointEvaluationService other = new DecisionPointEvaluationService(points, untouched);

        assertThatThrownBy(() -> other.outcomes(UUID.randomUUID(), OutcomeFilter.all(), PAGE, ORGA))
                .isInstanceOf(DecisionPointNotFoundException.class);
        verifyNoInteractions(untouched);
    }

    @Test
    void theServiceRequiresAllCollaborators() {
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointEvaluationService(null, assignments));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointEvaluationService(points, null));
    }
}
