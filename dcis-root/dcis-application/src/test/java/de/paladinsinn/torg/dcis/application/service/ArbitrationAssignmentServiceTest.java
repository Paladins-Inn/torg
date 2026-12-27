/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeAssigned;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeNeeded;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationWithoutJudge;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.JudgeAssignmentPolicy;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;

import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLAIMANT_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.OTHER_JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.RESPONDENT_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.TEXTS;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.arbitration;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.profile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The automatic assignment of the preceding judge (ADR-060): conflicts, the judge who has gone longest without an
 * assignment, the excluded judge, the error entry without a free judge, and the release of a former judge.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ArbitrationAssignmentServiceTest {
    private static final UUID THIRD_JUDGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000c09");

    @Mock
    private ArbitrationPersistencePort persistence;
    @Mock
    private UserProfilePersistencePort profiles;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private final Map<UUID, Arbitration> store = new HashMap<>();
    private final Map<UUID, UserProfile> profileStore = new HashMap<>();
    private final List<UserProfile> judges = new ArrayList<>();
    private final Map<UUID, OffsetDateTime> lastAssignments = new HashMap<>();
    private final Set<ArbitrationBlock> blocks = new java.util.HashSet<>();
    private ArbitrationFixtures.RecordingEvents events;
    private ArbitrationAssignmentService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        events = ArbitrationFixtures.events(historyPersistence);
        service = new ArbitrationAssignmentService(persistence, profiles, new JudgeAssignmentPolicy(),
                events, CLOCK);
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(store.get(call.getArgument(0))));
        when(persistence.save(any())).thenAnswer(call -> {
            Arbitration saved = call.getArgument(0);
            store.put(saved.getId(), saved);
            return saved;
        });
        when(persistence.findActiveBlocksOf(any())).thenAnswer(call -> Set.copyOf(blocks));
        when(persistence.lastJudgeAssignments(any())).thenAnswer(call -> Map.copyOf(lastAssignments));
        when(profiles.findAll(any(UserProfileSearch.class))).thenAnswer(call -> List.copyOf(judges));
        when(profiles.findAllById(any())).thenAnswer(call -> ((java.util.Collection<UUID>) call.getArgument(0))
                .stream().map(profileStore::get).filter(java.util.Objects::nonNull).toList());
        profileStore.put(CLAIMANT_ID, profile(CLAIMANT_ID, UserRole.HANDLER));
        profileStore.put(RESPONDENT_ID, profile(RESPONDENT_ID, UserRole.COMMANDER));
    }

    private Arbitration stored(final Arbitration arbitration) {
        store.put(arbitration.getId(), arbitration);
        return arbitration;
    }

    private void judges(final UUID... ids) {
        for (UUID id : ids) {
            judges.add(profile(id, UserRole.JUDGE));
        }
    }

    private HistoryEntry savedEntry() {
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(historyPersistence, org.mockito.Mockito.atLeastOnce()).append(entry.capture());
        return entry.getValue();
    }

    @Test
    void theConstructorRejectsMissingCollaborators() {
        JudgeAssignmentPolicy policy = new JudgeAssignmentPolicy();
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationAssignmentService(
                null, profiles, policy, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationAssignmentService(
                persistence, null, policy, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationAssignmentService(
                persistence, profiles, null, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationAssignmentService(
                persistence, profiles, policy, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationAssignmentService(
                persistence, profiles, policy, events, null));
    }

    @Test
    void theJudgeWhoHasGoneLongestWithoutAnAssignmentGetsANewCase() {
        Arbitration arbitration = stored(arbitration().toBuilder().judge(null).judgeAssignedAt(null).build());
        judges(JUDGE_ID, OTHER_JUDGE_ID);
        lastAssignments.put(JUDGE_ID, NOW.minusDays(1));
        lastAssignments.put(OTHER_JUDGE_ID, NOW.minusDays(5));

        assertThat(service.assignAutomatically(arbitration.getId(), null)).contains(OTHER_JUDGE_ID);

        Arbitration result = store.get(arbitration.getId());
        assertThat(result.getJudge()).isEqualTo(OTHER_JUDGE_ID);
        assertThat(result.getJudgeAssignedAt()).isEqualTo(NOW);
        HistoryEntry entry = savedEntry();
        assertThat(entry.getData()).isEqualTo("Assigned preceding judge " + OTHER_JUDGE_ID);
        assertThat(entry.getCreator()).isNull();
        assertThat(entry.getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(events.published).containsExactly(
                new ArbitrationJudgeAssigned(arbitration.getId(), OTHER_JUDGE_ID, true));
    }

    @Test
    void conflictingDeactivatedAndExcludedJudgesAreLeftOut() {
        Arbitration arbitration = stored(arbitration().toBuilder().judge(null).build());
        judges(JUDGE_ID, OTHER_JUDGE_ID, THIRD_JUDGE_ID);
        UserProfile deactivated = profile(UUID.randomUUID(), UserRole.JUDGE).toBuilder().deleted(NOW).build();
        judges.add(deactivated);
        judges.add(profile(UUID.randomUUID(), UserRole.HANDLER));
        profileStore.put(CLAIMANT_ID, profileStore.get(CLAIMANT_ID).toBuilder().blacklist(Set.of(JUDGE_ID)).build());
        blocks.add(ArbitrationBlock.of(RESPONDENT_ID, THIRD_JUDGE_ID, null));

        assertThat(service.assignAutomatically(arbitration.getId(), OTHER_JUDGE_ID)).isEmpty();

        Arbitration result = store.get(arbitration.getId());
        assertThat(result.getJudge()).isNull();
        assertThat(savedEntry().getData()).isEqualTo("No judge could be assigned to the arbitration");
        assertThat(events.published).containsExactly(new ArbitrationWithoutJudge(arbitration.getId()));
    }

    @Test
    void theExcludedJudgeIsReplacedWhenItStillPresides() {
        Arbitration arbitration = stored(arbitration());
        judges(JUDGE_ID, OTHER_JUDGE_ID);

        assertThat(service.assignAutomatically(arbitration.getId(), JUDGE_ID)).contains(OTHER_JUDGE_ID);
    }

    @Test
    void anArbitrationWithAnotherJudgeKeepsIt() {
        Arbitration arbitration = stored(arbitration());
        judges(OTHER_JUDGE_ID);

        assertThat(service.assignAutomatically(arbitration.getId(), OTHER_JUDGE_ID)).isEmpty();
        assertThat(service.assignAutomatically(arbitration.getId(), null)).isEmpty();
        verify(persistence, never()).save(any());
        assertThat(events.published).isEmpty();
    }

    @Test
    void missingDeletedAndConcludedArbitrationsGetNoJudge() {
        Arbitration deleted = stored(arbitration().toBuilder().judge(null).deleted(NOW).build());
        Arbitration concluded = stored(arbitration().toBuilder().judge(null).judgment("SYN judgment").build());
        judges(OTHER_JUDGE_ID);

        assertThat(service.assignAutomatically(UUID.randomUUID(), null)).isEmpty();
        assertThat(service.assignAutomatically(deleted.getId(), null)).isEmpty();
        assertThat(service.assignAutomatically(concluded.getId(), null)).isEmpty();
        verify(persistence, never()).save(any());
    }

    @Test
    void aFormerJudgeIsReleasedFromEveryActiveArbitration() {
        Arbitration first = stored(arbitration());
        Arbitration second = stored(arbitration());
        when(persistence.findActiveByJudge(JUDGE_ID)).thenReturn(List.of(first, second));

        assertThat(service.releaseJudge(JUDGE_ID)).isEqualTo(2);

        assertThat(store.get(first.getId()).getJudge()).isNull();
        assertThat(store.get(second.getId()).getJudgeAssignedAt()).isNull();
        assertThat(savedEntry().getData()).isEqualTo("Removed preceding judge " + JUDGE_ID);
        assertThat(events.published).containsExactly(new ArbitrationJudgeNeeded(first.getId(), JUDGE_ID),
                new ArbitrationJudgeNeeded(second.getId(), JUDGE_ID));
    }

    @Test
    void aJudgeWithoutArbitrationsReleasesNothing() {
        when(persistence.findActiveByJudge(JUDGE_ID)).thenReturn(List.of());

        assertThat(service.releaseJudge(JUDGE_ID)).isZero();
        assertThat(events.published).isEmpty();
    }

    @Test
    void theBarOfAJudgeLooksAtTheBlacklistsAndBlocksOfTheParties() {
        Arbitration arbitration = arbitration();

        assertThat(service.isBarred(arbitration, OTHER_JUDGE_ID)).isFalse();
        assertThat(service.isBarred(arbitration, CLAIMANT_ID)).isTrue();
        blocks.add(ArbitrationBlock.of(OTHER_JUDGE_ID, CLAIMANT_ID, null));
        assertThat(service.isBarred(arbitration, OTHER_JUDGE_ID)).isTrue();
    }

    // ---- domain events (ADR-053, ADR-060): no use case skips its event ----

    @Test
    void anAutomaticAssignmentPublishesAJudgeAssignedEventOfTheOrganisation() {
        Arbitration arbitration = stored(arbitration().toBuilder().judge(null).judgeAssignedAt(null).build());
        judges(OTHER_JUDGE_ID);

        service.assignAutomatically(arbitration.getId(), null);

        ArbitrationEvent event = EventAsserts.assertEvent(events.single(ArbitrationEvent.class),
                DcisChange.JUDGE_ASSIGNED, null, null, HistoryEntries.action(HistoryOwner.of(arbitration),
                        HistoryAction.JUDGE_ASSIGNED, OTHER_JUDGE_ID));
        assertThat(event.arbitration().getJudge()).isEqualTo(OTHER_JUDGE_ID);
        assertThat(events.all).extracting(published -> published.getClass().getSimpleName())
                .containsExactly("ArbitrationEvent", "ArbitrationJudgeAssigned");
    }

    @Test
    void noFreeJudgePublishesAWithoutJudgeEventOfTheOrganisation() {
        Arbitration arbitration = stored(arbitration().toBuilder().judge(null).build());

        assertThat(service.assignAutomatically(arbitration.getId(), null)).isEmpty();

        ArbitrationEvent event = EventAsserts.assertEvent(events.single(ArbitrationEvent.class),
                DcisChange.WITHOUT_JUDGE, null, null,
                HistoryEntries.action(HistoryOwner.of(arbitration), HistoryAction.JUDGE_MISSING));
        assertThat(event.arbitration().getJudge()).isNull();
        assertThat(events.all).extracting(published -> published.getClass().getSimpleName())
                .containsExactly("ArbitrationEvent", "ArbitrationWithoutJudge");
    }

    @Test
    void releasingAFormerJudgePublishesAnUpdatedEventPerArbitration() {
        Arbitration first = stored(arbitration());
        Arbitration second = stored(arbitration());
        when(persistence.findActiveByJudge(JUDGE_ID)).thenReturn(List.of(first, second));

        service.releaseJudge(JUDGE_ID);

        assertThat(events.history(ArbitrationEvent.class)).hasSize(2);
        ArbitrationEvent firstEvent = EventAsserts.assertEvent(events.history(ArbitrationEvent.class).get(0),
                DcisChange.UPDATED, null, null,
                HistoryEntries.action(HistoryOwner.of(first), HistoryAction.JUDGE_REMOVED, JUDGE_ID));
        assertThat(firstEvent.arbitration().getJudge()).isNull();
        EventAsserts.assertEvent(events.history(ArbitrationEvent.class).get(1), DcisChange.UPDATED, null, null,
                HistoryEntries.action(HistoryOwner.of(second), HistoryAction.JUDGE_REMOVED, JUDGE_ID));
        assertThat(savedEntry().getCreator()).isNull();
    }

    @Test
    void noChangeOfTheAssignmentPublishesNoHistoryEvent() {
        Arbitration arbitration = stored(arbitration());
        judges(OTHER_JUDGE_ID);
        when(persistence.findActiveByJudge(JUDGE_ID)).thenReturn(List.of());

        service.assignAutomatically(arbitration.getId(), null);
        service.releaseJudge(JUDGE_ID);

        assertThat(events.all).isEmpty();
    }
}
