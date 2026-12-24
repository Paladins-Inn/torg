/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import java.util.Objects;
import java.util.UUID;

/**
 * An arbitration was created (ADR-060). Its automatic judge assignment ran before this event.
 *
 * @param arbitration the id of the arbitration.
 * @author klenkes74
 * @since 2.2.0
 */
public record ArbitrationCreated(UUID arbitration) implements DcisEvent {
    /**
     * @param arbitration the id of the arbitration.
     */
    public ArbitrationCreated {
        Objects.requireNonNull(arbitration, "arbitration");
    }
}
