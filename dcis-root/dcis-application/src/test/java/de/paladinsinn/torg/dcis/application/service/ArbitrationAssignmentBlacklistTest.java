/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.JudgeAssignmentPolicy;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLAIMANT_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.OTHER_JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.RESPONDENT_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.TEXTS;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.arbitration;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.profile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** The blacklist of the judge counts as well: a party on the blacklist of a judge bars the judge (ADR-060). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ArbitrationAssignmentBlacklistTest {
    @Mock
    private ArbitrationPersistencePort persistence;
    @Mock
    private UserProfilePersistencePort profiles;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private final Map<UUID, UserProfile> profileStore = new HashMap<>();
    private final Map<UUID, Arbitration> store = new HashMap<>();
    private ArbitrationAssignmentService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        service = new ArbitrationAssignmentService(persistence, profiles, new JudgeAssignmentPolicy(),
                new HistoryService(historyPersistence, TEXTS, CLOCK), new ArbitrationFixtures.RecordingEvents(), CLOCK);
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(store.get(call.getArgument(0))));
        when(persistence.save(any(), any())).thenAnswer(call -> {
            Arbitration saved = call.getArgument(0);
            store.put(saved.getId(), saved);
            return saved;
        });
        when(persistence.findActiveBlocksOf(any())).thenReturn(Set.of());
        when(persistence.lastJudgeAssignments(any())).thenReturn(Map.of());
        when(profiles.findAll(any(UserProfileSearch.class))).thenAnswer(call -> profileStore.values().stream()
                .filter(found -> found.hasRole(UserRole.JUDGE)).toList());
        when(profiles.findAllById(any())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0))
                .stream().map(profileStore::get).filter(Objects::nonNull).toList());
        profileStore.put(CLAIMANT_ID, profile(CLAIMANT_ID, UserRole.HANDLER));
        profileStore.put(RESPONDENT_ID, profile(RESPONDENT_ID, UserRole.HANDLER));
        profileStore.put(JUDGE_ID, profile(JUDGE_ID, UserRole.JUDGE).toBuilder().blacklist(Set.of(CLAIMANT_ID)).build());
        profileStore.put(OTHER_JUDGE_ID, profile(OTHER_JUDGE_ID, UserRole.JUDGE));
    }

    @Test
    void aJudgeWithAPartyOnTheOwnBlacklistIsBarredAndNeverChosen() {
        Arbitration arbitration = arbitration().toBuilder().judge(null).judgeAssignedAt(null).build();
        store.put(arbitration.getId(), arbitration);

        assertThat(service.isBarred(arbitration, JUDGE_ID)).isTrue();
        assertThat(service.isBarred(arbitration, OTHER_JUDGE_ID)).isFalse();
        assertThat(service.assignAutomatically(arbitration.getId(), null)).contains(OTHER_JUDGE_ID);
    }

    @Test
    void aJudgeWithoutAProfileHasNoBlacklist() {
        Arbitration arbitration = arbitration();

        assertThat(service.isBarred(arbitration, UUID.randomUUID())).isFalse();
        assertThat(service.isBarred(arbitration, null)).isFalse();
    }

    @Test
    void theStandingConflictIgnoresTheBlacklists() {
        Arbitration arbitration = arbitration();

        assertThat(service.hasStandingConflict(arbitration, JUDGE_ID)).isFalse();
        assertThat(service.hasStandingConflict(arbitration, CLAIMANT_ID)).isTrue();
    }
}
