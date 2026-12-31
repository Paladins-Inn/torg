/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * A handler blocked from one briefing (ADR-056): the handler registers no operative for the briefing, and nobody
 * registers or adds an operative of the handler. The commander of the briefing, a judge, or an admin blocks and unblocks
 * the handler. The block belongs to the briefing but lives outside its aggregate, so a block changes neither the
 * briefing nor its version. It changes neither the blacklists of the user profiles nor the arbitration-blocklist.
 *
 * @param briefing  the id of the briefing.
 * @param handler   the id of the user profile of the blocked handler.
 * @param blockedBy the id of the user profile that blocked the handler; {@code null} if unknown or purged.
 * @param created   the time of the block.
 * @author klenkes74
 * @since 5.0.1
 */
public record BriefingHandlerBlock(UUID briefing, UUID handler, UUID blockedBy, OffsetDateTime created) {
    /**
     * Validates the block.
     *
     * @param briefing  the id of the briefing.
     * @param handler   the id of the blocked handler.
     * @param blockedBy the user profile that blocked the handler.
     * @param created   the time of the block.
     */
    public BriefingHandlerBlock {
        Objects.requireNonNull(briefing, "briefing");
        Objects.requireNonNull(handler, "handler");
        Objects.requireNonNull(created, "created");
    }
}
