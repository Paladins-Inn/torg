/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Perk;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogCategoryRegistryTest {

    @Test
    void registersCompleteDescriptorForAllSeventeenCatalogAreas() {
        assertThat(CatalogCategoryRegistry.all()).hasSize(17);

        for (CatalogArea area : CatalogArea.values()) {
            var descriptor = CatalogCategoryRegistry.forArea(area);
            assertThat(descriptor.area()).isEqualTo(area);
            assertThat(descriptor.columns()).isNotEmpty();
            assertThat(descriptor.columns().getFirst().kind())
                    .isEqualTo(ColumnDescriptor.CellKind.PRIMARY_LINK);
            assertThat(descriptor.detailSections()).isNotEmpty();
        }
    }

    @Test
    void extractsColumnsAndDirectGroupingsForPerksAndItems() {
        UUID id = UUID.randomUUID();
        Perk perk = new Perk(id, "Ace Pilot", ClearanceLevel.BETA, Set.of("core-rulebook"),
                false, Set.of("universal"), "prowess", "Air vehicles", "Soak damage", null);
        var perkDesc = CatalogCategoryRegistry.forArea(CatalogArea.PERK, Perk.class);

        assertThat(perkDesc.extractDirectGroupingKeys(perk, GroupingDimension.PERK_GROUP))
                .containsExactly("prowess");
        assertThat(perkDesc.extractDirectGroupingKeys(perk, GroupingDimension.CLEARANCE))
                .containsExactly("beta");

        Item item = new Item(id, "Laser Pistol", ClearanceLevel.GAMMA, Set.of("core-rulebook"),
                "energy-weapons", Set.of("tharkold"), "24", null, 1200L, 7, "16", "Cell", "20/40/80", "Beam", null, "Text", null);
        var itemDesc = CatalogCategoryRegistry.forArea(CatalogArea.ITEM, Item.class);

        assertThat(itemDesc.extractDirectGroupingKeys(item, GroupingDimension.ITEM_TYPE))
                .containsExactly("energy-weapons");
        assertThat(itemDesc.columns().get(4).textExtractor().apply(item)).isEqualTo("T24");
        assertThat(itemDesc.columns().get(5).textExtractor().apply(item)).isEqualTo("1200 (7)");
    }

    @Test
    void formatsPriceForMoneyOnlyInfluenceOnlyAndBothAbsent() {
        UUID id = UUID.randomUUID();
        var itemDesc = CatalogCategoryRegistry.forArea(CatalogArea.ITEM, Item.class);

        Item moneyOnly = new Item(id, "Cheap Knife", ClearanceLevel.GAMMA, Set.of("core-rulebook"),
                "melee-weapons", Set.of("tharkold"), null, null, 15L, null, null, null, null, null, null, null, null);
        Item influenceOnly = new Item(id, "Requisition Slip", ClearanceLevel.GAMMA, Set.of("core-rulebook"),
                "gear", Set.of("tharkold"), null, null, null, 10, null, null, null, null, null, null, null);
        Item noPrice = new Item(id, "Priceless Relic", ClearanceLevel.GAMMA, Set.of("core-rulebook"),
                "gear", Set.of("tharkold"), null, null, null, null, null, null, null, null, null, null, null);

        assertThat(itemDesc.columns().get(5).textExtractor().apply(moneyOnly)).isEqualTo("15");
        assertThat(itemDesc.columns().get(5).textExtractor().apply(influenceOnly)).isEqualTo("(10)");
        assertThat(itemDesc.columns().get(5).textExtractor().apply(noPrice)).isNullOrEmpty();
    }
}
