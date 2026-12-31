/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.BriefingHandlerBlock;

import java.util.List;
import java.util.UUID;

/**
 * Driven port: the handlers blocked from a briefing (ADR-056). A block lives outside the aggregate of the briefing, so
 * it changes neither the briefing nor its version. The adapter checks no caller: the use cases decide who sees and
 * changes the blocks.
 *
 * @author klenkes74
 * @since 5.0.1
 */
public interface BriefingHandlerBlockPersistencePort {
    /**
     * @param briefing the id of the briefing.
     * @return the blocks of the briefing, the oldest first.
     */
    List<BriefingHandlerBlock> findByBriefing(UUID briefing);

    /**
     * Stores the block in the transaction of the caller; a handler blocked already keeps the first block.
     *
     * @param block the block.
     * @return {@code true} if the handler was not blocked from the briefing before.
     */
    boolean save(BriefingHandlerBlock block);

    /**
     * Removes the block in the transaction of the caller.
     *
     * @param briefing the id of the briefing.
     * @param handler  the id of the user profile of the handler.
     * @return {@code true} if the handler was blocked from the briefing.
     */
    boolean delete(UUID briefing, UUID handler);
}
