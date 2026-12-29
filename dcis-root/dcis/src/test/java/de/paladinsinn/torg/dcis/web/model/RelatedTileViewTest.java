/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The tile beside a form or a detail page: empty only without a mission tile and without a note tile.
 */
class RelatedTileViewTest {
    private final MissionTileView mission = new MissionTileView("/missions/1", "SYN Mission", null, "2026-12-22",
            true, "SYN Faction", false, null);
    private final NoteTile note = mock(NoteTile.class);

    @Test
    void theViewIsEmptyOnlyWithoutBothTiles() {
        assertThat(new RelatedTileView(null, null, null).empty()).isTrue();
        assertThat(new RelatedTileView(null, mission, null).empty()).isFalse();
        assertThat(new RelatedTileView(null, null, note).empty()).isFalse();
    }
}
