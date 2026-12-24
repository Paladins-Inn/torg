/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import java.util.Objects;
import java.util.UUID;

/**
 * The automatic assignment found no judge free of conflicts (ADR-060): the arbitration has no preceding judge,
 * and its history records an error message. An admin assigns a judge by hand.
 *
 * @param arbitration the id of the arbitration.
 * @author klenkes74
 * @since 2.2.0
 */
public record ArbitrationWithoutJudge(UUID arbitration) implements DcisEvent {
    /**
     * @param arbitration the id of the arbitration.
     */
    public ArbitrationWithoutJudge {
        Objects.requireNonNull(arbitration, "arbitration");
    }
}
