/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.web.model.DecisionPointTileView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * The tiles of the rated decision points of the faction of the session below the article of the home page (ADR-062).
 * Only rated decision points that are not deleted appear, the latest target time first, so the page shows the same to
 * every visitor.
 */
@Component
@RequiredArgsConstructor
public class HomeDecisionPoints {
    /** The most decision points the home page shows. */
    static final int LIMIT = 6;

    private final DecisionPointQuery query;
    private final DecisionPointViewMapper mapper;

    /**
     * @param frame   the layout data.
     * @param faction the faction of the session.
     * @return the tiles of the rated decision points of the faction.
     */
    public List<DecisionPointTileView> tiles(final Frame frame, final String faction) {
        return mapper.tiles(frame, query.ratedOfFaction(faction, PageSupport.pageRequest(1, LIMIT)).content(),
                query::state);
    }
}
