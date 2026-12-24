/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationBlacklistNotice;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLAIMANT;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLAIMANT_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.OTHER_JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.STRANGER_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.arbitration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A party puts the preceding judge of an active arbitration on its blacklist: the arbitration notes it in its history,
 * and the judge stays (F48, ADR-060).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ArbitrationBlacklistServiceTest {
    @Mock
    private ArbitrationPersistencePort persistence;
    @Mock
    private HistoryPersistencePort historyPersistence;

    /** The English text as {@code history-texts.properties} has it; other keys answer themselves. */
    private static final HistoryTextPort TEXTS = (key, arguments) -> java.text.MessageFormat.format(
            HistoryAction.BLACKLISTED.key().equals(key)
                    ? "Party {1} put the preceding judge {2} on their own blacklist; the assignment stays"
                    : key.equals("history.owner.arbitration") ? "arbitration" : key, arguments);

    private ArbitrationBlacklistService service;

    @BeforeEach
    void setUp() {
        service = new ArbitrationBlacklistService(persistence,
                new HistoryService(historyPersistence, TEXTS, CLOCK));
        when(historyPersistence.append(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void theServiceNeedsItsCollaborators() {
        HistoryService history = new HistoryService(historyPersistence, TEXTS, CLOCK);
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationBlacklistService(null, history));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationBlacklistService(persistence, null));
    }

    @Test
    void thePresidingJudgeOnTheBlacklistOfAPartyIsNotedInTheHistoryOfTheArbitration() {
        Arbitration arbitration = arbitration();
        when(persistence.findActiveByJudge(JUDGE_ID)).thenReturn(List.of(arbitration));

        List<UUID> affected = service.judgesStay(CLAIMANT, CLAIMANT_ID, Set.of(JUDGE_ID));

        assertThat(affected).containsExactly(arbitration.getId());
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(historyPersistence).append(entry.capture());
        assertThat(entry.getValue().getOwnerType()).isEqualTo(HistoryOwnerType.ARBITRATION);
        assertThat(entry.getValue().getOwnerId()).isEqualTo(arbitration.getId());
        assertThat(entry.getValue().getType()).isEqualTo(HistoryType.PRIVATE);
        assertThat(entry.getValue().getCreator()).isEqualTo(CLAIMANT_ID);
        // The entry names the profiles by their ids, never by a name or an email address.
        assertThat(entry.getValue().getData()).contains(CLAIMANT_ID.toString(), JUDGE_ID.toString())
                .doesNotContain("syn-claimant");
        verify(persistence, never()).save(any(), any());
    }

    @Test
    void severalArbitrationsGetOneEntryEachInTheOrderOfTheirIds() {
        Arbitration first = arbitration().toBuilder().id(UUID.fromString("00000000-0000-4000-8000-0000000000a1"))
                .build();
        Arbitration second = arbitration().toBuilder().id(UUID.fromString("00000000-0000-4000-8000-0000000000a2"))
                .judge(OTHER_JUDGE_ID).build();
        when(persistence.findActiveByJudge(JUDGE_ID)).thenReturn(List.of(first));
        when(persistence.findActiveByJudge(OTHER_JUDGE_ID)).thenReturn(List.of(second));

        List<UUID> affected = service.judgesStay(CLAIMANT, CLAIMANT_ID, Set.of(JUDGE_ID, OTHER_JUDGE_ID));

        assertThat(affected).containsExactly(first.getId(), second.getId());
        verify(historyPersistence, org.mockito.Mockito.times(2)).append(any());
    }

    @Test
    void anArbitrationWithoutTheCallerAsPartyIsNotAffected() {
        when(persistence.findActiveByJudge(JUDGE_ID)).thenReturn(List.of(arbitration()));

        assertThat(service.judgesStay(CLAIMANT, STRANGER_ID, Set.of(JUDGE_ID))).isEmpty();
        assertThat(service.affected(STRANGER_ID, Set.of(JUDGE_ID))).isEmpty();
        verify(historyPersistence, never()).append(any());
    }

    @Test
    void aProfileThatPresidesNothingActiveAffectsNothing() {
        // A concluded or deleted arbitration is not active: the persistence port does not return it.
        when(persistence.findActiveByJudge(JUDGE_ID)).thenReturn(List.of());

        assertThat(service.judgesStay(CLAIMANT, CLAIMANT_ID, Set.of(JUDGE_ID))).isEmpty();
        verify(historyPersistence, never()).append(any());
    }

    @Test
    void theQueryNamesTheAffectedArbitrationsWithoutWritingAnything() {
        Arbitration arbitration = arbitration();
        when(persistence.findActiveByJudge(JUDGE_ID)).thenReturn(List.of(arbitration));

        assertThat(service.affected(CLAIMANT_ID, Set.of(JUDGE_ID))).containsExactly(arbitration.getId());
        verify(historyPersistence, never()).append(any());
    }

    @Test
    void theNoticeWithoutArbitrationsNotesNothing() {
        assertThat(ArbitrationBlacklistNotice.NONE.judgesStay(CLAIMANT, CLAIMANT_ID, Set.of(JUDGE_ID))).isEmpty();
        assertThat(ArbitrationBlacklistNotice.NONE.affected(CLAIMANT_ID, Set.of(JUDGE_ID))).isEmpty();
    }
}
