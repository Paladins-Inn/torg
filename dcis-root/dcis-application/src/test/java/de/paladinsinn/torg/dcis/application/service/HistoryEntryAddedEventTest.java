/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.domain.event.DcisEvent;
import de.paladinsinn.torg.dcis.domain.event.HistoryEntryAdded;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** An added manual history entry publishes its event; a refused one publishes nothing (ADR-053). */
class HistoryEntryAddedEventTest {
    private static final UUID MISSION = UUID.fromString("0c000000-0000-4000-8000-000000000001");
    private static final UUID ACTOR = UUID.fromString("0c000000-0000-4000-8000-000000000002");

    @Test
    void anAddedEntryNamesTheObjectAndTheUser() {
        HistoryPersistencePort persistence = mock(HistoryPersistencePort.class);
        when(persistence.append(any())).thenAnswer(call -> call.getArgument(0));
        List<DcisEvent> published = new ArrayList<>();
        var service = new HistoryService(persistence, mock(HistoryTextPort.class), Clock.systemUTC(), published::add);
        var owner = new HistoryOwner(HistoryOwnerType.MISSION, MISSION, null);
        var admin = new OperativeCaller("syn-admin", Set.of("ADMIN"), ACTOR);

        service.add(owner, HistoryType.PUBLIC, "Synthetic entry", admin);
        assertThatExceptionOfType(InvalidOperativeException.class)
                .isThrownBy(() -> service.add(owner, HistoryType.PUBLIC, " ", admin));

        assertThat(published).containsExactly(new HistoryEntryAdded(HistoryOwnerType.MISSION, MISSION, ACTOR));
    }

    @Test
    void theEventNeedsTheObjectAndTheUser() {
        assertThatNullPointerException().isThrownBy(() -> new HistoryEntryAdded(null, MISSION, ACTOR));
        assertThatNullPointerException()
                .isThrownBy(() -> new HistoryEntryAdded(HistoryOwnerType.MISSION, null, ACTOR));
        assertThatNullPointerException()
                .isThrownBy(() -> new HistoryEntryAdded(HistoryOwnerType.MISSION, MISSION, null));
    }
}
