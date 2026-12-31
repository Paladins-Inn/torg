/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** The names of the catalog areas in the routing keys of the events (ADR-003). */
class CatalogAreaEventNameTest {

    @Test
    void everyAreaHasTheNameOfTheEventCatalogue() {
        assertThat(Arrays.stream(CatalogArea.values()).map(CatalogArea::eventName)).containsExactly("race", "perk",
                "perk-group", "spell", "spell-list", "miracle", "miracle-list", "power", "power-list", "item", "vehicle",
                "cosm", "shard", "threat", "publication", "tag", "deck", "faction");
    }
}
