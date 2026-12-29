/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import static org.mockito.Mockito.verifyNoInteractions;
import java.time.LocalDate;
import de.paladinsinn.torg.cen.domain.Campaign;
import de.paladinsinn.torg.cen.application.port.in.CampaignEventCommand;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The repetition of an event that meets a parallel change of an article (ADR-065): only a failed version check is
 * repeated, and only a few times; every other failure rejects the message at once.
 */
class DcisEventListenerTest {
    private final SourceEventCommand ingestion = mock(SourceEventCommand.class);
    private final CampaignEventCommand campaigns = mock(CampaignEventCommand.class);
    private final DcisEventListener listener = new DcisEventListener(ingestion, campaigns,
            new DcisEventMapperImpl());
    private final OperativeUpdatedV1 event = new OperativeUpdatedV1();

    @BeforeEach
    void setUp() {
        event.setId(UUID.fromString("00000000-0000-4000-8000-0000000000c2"));
        event.setVersion(1);
    }

    @Test
    void aParallelChangeRepeatsTheEvent() {
        when(ingestion.ingest(any())).thenThrow(new OptimisticLockingFailureException("SYN"))
                .thenReturn(SourceEventCommand.IngestionResult.UPDATED);

        listener.on(event);

        verify(ingestion, times(2)).ingest(any());
    }

    @Test
    void aDeadlockRepeatsTheEvent() {
        when(ingestion.ingest(any())).thenThrow(new CannotAcquireLockException("SYN"))
                .thenReturn(SourceEventCommand.IngestionResult.UPDATED);

        listener.on(event);

        verify(ingestion, times(2)).ingest(any());
    }

    @Test
    void theLastConflictRejectsTheMessage() {
        when(ingestion.ingest(any())).thenThrow(new OptimisticLockingFailureException("SYN"));

        assertThatThrownBy(() -> listener.on(event)).isInstanceOf(OptimisticLockingFailureException.class);

        verify(ingestion, times(DcisEventListener.MAX_ATTEMPTS)).ingest(any());
    }

    @Test
    void anotherFailureRejectsTheMessageAtOnce() {
        when(ingestion.ingest(any())).thenThrow(new IllegalStateException("SYN"));

        assertThatThrownBy(() -> listener.on(event)).isInstanceOf(IllegalStateException.class);

        verify(ingestion, times(1)).ingest(any());
    }

    @Test
    void theFlagOfTheEventReachesTheSourceCopy() {
        event.setPseudonymized(true);

        listener.on(event);

        verify(ingestion).ingest(argThat(source -> source.pseudonymized()));
    }

    @Test
    void anEventOfTheCampaignReachesOnlyItsUseCase() {
        CampaignUpdatedV1 campaign = new CampaignUpdatedV1();
        campaign.setSlug(Campaign.ONLY_SLUG);
        campaign.setVersion(4);
        campaign.setCed(LocalDate.of(2018, 3, 31));

        listener.on(campaign);

        verify(campaigns).update(new Campaign(Campaign.ONLY_SLUG, 4, LocalDate.of(2018, 3, 31)));
        verifyNoInteractions(ingestion);
    }
}
