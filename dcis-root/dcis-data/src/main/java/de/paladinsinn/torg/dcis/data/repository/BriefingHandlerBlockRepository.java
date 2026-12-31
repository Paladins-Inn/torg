/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.BriefingHandlerBlock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the handlers blocked from the briefings (ADR-056).
 */
public interface BriefingHandlerBlockRepository
        extends JpaRepository<BriefingHandlerBlock, BriefingHandlerBlock.Key> {
    /**
     * @param briefing the id of the briefing.
     * @return the blocks of the briefing, the oldest first, then by the handler.
     */
    List<BriefingHandlerBlock> findByBriefingOrderByCreatedAscHandlerAsc(UUID briefing);
}
