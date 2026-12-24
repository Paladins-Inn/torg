/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import java.util.Objects;
import java.util.UUID;

/**
 * A judge became the preceding judge of an arbitration (ADR-060), by the automatic assignment or by an admin.
 *
 * @param arbitration the id of the arbitration.
 * @param judge       the id of the user profile of the judge.
 * @param automatic   {@code true} for the automatic assignment, {@code false} for the assignment of an admin.
 * @author klenkes74
 * @since 2.2.0
 */
public record ArbitrationJudgeAssigned(UUID arbitration, UUID judge, boolean automatic) implements DcisEvent {
    /**
     * @param arbitration the id of the arbitration.
     * @param judge       the id of the user profile of the judge.
     * @param automatic   whether the assignment was automatic.
     */
    public ArbitrationJudgeAssigned {
        Objects.requireNonNull(arbitration, "arbitration");
        Objects.requireNonNull(judge, "judge");
    }
}
