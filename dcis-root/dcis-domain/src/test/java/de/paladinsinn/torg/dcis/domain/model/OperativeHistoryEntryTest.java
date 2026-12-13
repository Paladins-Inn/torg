/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.codex.domain.model.SuccessState;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeHistoryEntryTest {
    @Test
    void appliesTheMissionDefaults() {
        OperativeHistoryEntry entry = OperativeHistoryEntry.builder().missionName("Relics of Power").build();

        assertThat(entry.getMissionUid()).isNotNull();
        assertThat(entry.getXp()).isEqualTo(5);
        assertThat(entry.getPayment()).isEqualTo(200);
        assertThat(entry.getSuccess()).isEqualTo(SuccessState.NONE);
        assertThat(entry.getReport()).isNull();
    }

    @Test
    void equalityIsBasedOnTheMissionUid() {
        UUID mission = UUID.randomUUID();
        OperativeHistoryEntry first = OperativeHistoryEntry.builder().missionUid(mission).xp(5).build();

        assertThat(first)
                .isEqualTo(first.toBuilder().xp(10).success(SuccessState.GOOD).build())
                .isNotEqualTo(OperativeHistoryEntry.builder().xp(5).build());
        assertThat(first.toString()).contains(mission.toString());
    }
}
