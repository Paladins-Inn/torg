/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationJudgeConflictException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationSubjectNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidArbitrationException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationCreated;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeAssigned;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeNeeded;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPolicy;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.TEXTS;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.arbitration;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.profile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A presiding judge who is barred gives no judgment (defence in depth, ADR-060). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ArbitrationServiceBarredJudgmentTest {
    @Mock
    private ArbitrationPersistencePort persistence;
    @Mock
    private UserProfilePersistencePort profiles;
    @Mock
    private ArbitrationSubjects subjects;
    @Mock
    private ArbitrationAssignmentService assignment;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private final Map<UUID, Arbitration> store = new HashMap<>();
    private ArbitrationService service;

    @BeforeEach
    void setUp() {
        service = new ArbitrationService(persistence, profiles, subjects, assignment, new ArbitrationPolicy(),
                ArbitrationFixtures.events(historyPersistence), CLOCK);
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(store.get(call.getArgument(0))));
        when(persistence.save(any())).thenAnswer(call -> call.getArgument(0));
        when(profiles.findById(any())).thenReturn(Optional.of(profile(JUDGE_ID, UserRole.JUDGE)));
    }

    @Test
    void aPresidingJudgeWithAStandingConflictCannotConcludeOrChange() {
        Arbitration arbitration = arbitration();
        store.put(arbitration.getId(), arbitration);
        when(assignment.hasStandingConflict(any(), eq(JUDGE_ID))).thenReturn(true);

        assertThatThrownBy(() -> service.conclude(arbitration.getId(), "SYN judgment", shown(arbitration), null, JUDGE))
                .isInstanceOf(ArbitrationJudgeConflictException.class);
        assertThatThrownBy(() -> service.update(arbitration.getId(), arbitration, null, null, JUDGE))
                .isInstanceOf(ArbitrationJudgeConflictException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void aLaterBlacklistEntryDoesNotBlockTheJudgment() {
        Arbitration arbitration = arbitration();
        store.put(arbitration.getId(), arbitration);
        // The blacklists count at the assignment only: the judge is barred for a new assignment, but has no standing conflict.
        when(assignment.isBarred(any(), eq(JUDGE_ID))).thenReturn(true);
        when(assignment.hasStandingConflict(any(), eq(JUDGE_ID))).thenReturn(false);

        assertThat(service.conclude(arbitration.getId(), "SYN judgment", shown(arbitration), null, JUDGE).isConcluded()).isTrue();
    }

    @Test
    void aJudgeWithoutStandingConflictAndAnAdminConclude() {
        Arbitration arbitration = arbitration();
        store.put(arbitration.getId(), arbitration);

        assertThat(service.conclude(arbitration.getId(), "SYN judgment", shown(arbitration), null, JUDGE).isConcluded()).isTrue();
        when(assignment.hasStandingConflict(any(), any())).thenReturn(true);
        assertThat(service.conclude(arbitration.getId(), "SYN corrected", shown(arbitration), null, ADMIN).getJudgment())
                .isEqualTo("SYN corrected");
    }

    /** What a page shows of the stored arbitration. */
    private static ArbitrationShown shown(final Arbitration arbitration) {
        return new ArbitrationShown(arbitration.getClaim(), arbitration.partyIds(), arbitration.getJudgment());
    }
}
