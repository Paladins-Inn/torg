/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The domain events of the arbitrations (ADR-060) name their arbitration or judge.
 */
class DcisEventTest {
    private static final UUID ARBITRATION = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    private static final UUID JUDGE = UUID.fromString("90000000-0000-4000-8000-0000000000a2");

    @Test
    void theEventsCarryTheirIds() {
        assertThat(new ArbitrationCreated(ARBITRATION).arbitration()).isEqualTo(ARBITRATION);
        assertThat(new ArbitrationWithoutJudge(ARBITRATION).arbitration()).isEqualTo(ARBITRATION);
        assertThat(new ArbitrationConcluded(ARBITRATION).arbitration()).isEqualTo(ARBITRATION);
        assertThat(new JudgeRoleLost(JUDGE).judge()).isEqualTo(JUDGE);
        ArbitrationJudgeAssigned assigned = new ArbitrationJudgeAssigned(ARBITRATION, JUDGE, true);
        assertThat(assigned.judge()).isEqualTo(JUDGE);
        assertThat(assigned.automatic()).isTrue();
    }

    @Test
    void theExcludedJudgeIsOptional() {
        assertThat(new ArbitrationJudgeNeeded(ARBITRATION, JUDGE).excluded()).contains(JUDGE);
        assertThat(new ArbitrationJudgeNeeded(ARBITRATION, null).excluded()).isEmpty();
    }

    @Test
    void theIdsAreMandatory() {
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationCreated(null));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationWithoutJudge(null));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationConcluded(null));
        assertThatNullPointerException().isThrownBy(() -> new JudgeRoleLost(null));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationJudgeNeeded(null, JUDGE));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationJudgeAssigned(null, JUDGE, false));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationJudgeAssigned(ARBITRATION, null, false));
    }
}
