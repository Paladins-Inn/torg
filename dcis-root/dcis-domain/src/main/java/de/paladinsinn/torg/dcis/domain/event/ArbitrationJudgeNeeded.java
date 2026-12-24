/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * An arbitration needs a preceding judge (ADR-060): after its creation, after its restoration without an
 * eligible judge, or after its judge resigned or lost the role {@code JUDGE}. The listener assigns a judge
 * automatically; the excluded judge never gets the case.
 *
 * @param arbitration   the id of the arbitration.
 * @param excludedJudge the id of the user profile of the judge who must not get the case; {@code null} for none.
 * @author klenkes74
 * @since 2.2.0
 */
public record ArbitrationJudgeNeeded(UUID arbitration, UUID excludedJudge) implements DcisEvent {
    /**
     * @param arbitration   the id of the arbitration.
     * @param excludedJudge the judge who must not get the case.
     */
    public ArbitrationJudgeNeeded {
        Objects.requireNonNull(arbitration, "arbitration");
    }

    /**
     * @return the judge who must not get the case, if there is one.
     */
    public Optional<UUID> excluded() {
        return Optional.ofNullable(excludedJudge);
    }
}
