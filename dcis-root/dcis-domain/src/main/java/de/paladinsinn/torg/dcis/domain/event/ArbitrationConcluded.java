/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import java.util.Objects;
import java.util.UUID;

/**
 * The preceding judge or an admin recorded the judgment of an arbitration (ADR-060).
 *
 * @param arbitration the id of the arbitration.
 * @author klenkes74
 * @since 2.2.0
 */
public record ArbitrationConcluded(UUID arbitration) implements DcisEvent {
    /**
     * @param arbitration the id of the arbitration.
     */
    public ArbitrationConcluded {
        Objects.requireNonNull(arbitration, "arbitration");
    }
}
