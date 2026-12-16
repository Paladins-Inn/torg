/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.opendata;

import de.paladinsinn.torg.codex.domain.markup.EntityType;

import java.util.List;

/**
 * The 14 product-bound catalog areas with their tables, as the data checks of the open data see them (ADR-047).
 *
 * @param table    the table of the entries
 * @param products the table with the products of the entries
 * @param owner    the column of the products table that points to the entry
 * @param type     the catalog area of the use cases
 */
record OpenArea(String table, String products, String owner, EntityType type) {

    /** The free tier: the product that makes an entry fully open ({@code OwnedProducts.FREE_TIER}). */
    static final String FREE_TIER = "core-rulebook";

    /** Columns that a teaser row keeps; every other column is {@code NULL} or a neutral placeholder. */
    static final List<String> TEASER_COLUMNS = List.of("id", "name", "slug", "slug_seed", "editorial_revision");

    static final List<OpenArea> ALL = List.of(
            new OpenArea("torg_cosm", "torg_cosm_products", "cosm_id", EntityType.COSM),
            new OpenArea("torg_item", "torg_item_products", "item_id", EntityType.ITEM),
            new OpenArea("torg_miracle", "torg_miracle_products", "miracle_id", EntityType.MIRACLE),
            new OpenArea("torg_miracle_list", "torg_miracle_list_products", "list_id", EntityType.MIRACLE_LIST),
            new OpenArea("torg_perk", "torg_perk_products", "perk_id", EntityType.PERK),
            new OpenArea("torg_perk_group", "torg_perk_group_products", "group_id", EntityType.GROUP),
            new OpenArea("torg_power", "torg_power_products", "power_id", EntityType.POWER),
            new OpenArea("torg_power_list", "torg_power_list_products", "list_id", EntityType.POWER_LIST),
            new OpenArea("torg_race", "torg_race_products", "race_id", EntityType.RACE),
            new OpenArea("torg_shard", "torg_shard_products", "shard_id", EntityType.SHARD),
            new OpenArea("torg_spell", "torg_spell_products", "spell_id", EntityType.SPELL),
            new OpenArea("torg_spell_list", "torg_spell_list_products", "list_id", EntityType.SPELL_LIST),
            new OpenArea("torg_threat", "torg_threat_products", "threat_id", EntityType.THREAT),
            new OpenArea("torg_vehicle", "torg_vehicle_products", "vehicle_id", EntityType.VEHICLE));

    /** SQL condition on the alias {@code e}: the entry is fully open (its products contain the free tier). */
    String fullyOpen() {
        return "EXISTS (SELECT 1 FROM " + products + " p WHERE p." + owner + " = e.id AND p.product = '"
                + FREE_TIER + "')";
    }

    /** SQL condition on the alias {@code e}: the entry has products but not the free tier (a teaser row). */
    String teaser() {
        return "NOT " + fullyOpen() + " AND EXISTS (SELECT 1 FROM " + products + " p WHERE p." + owner + " = e.id)";
    }

    /** SQL condition on the alias {@code e}: the entry has no products. */
    String withoutProducts() {
        return "NOT EXISTS (SELECT 1 FROM " + products + " p WHERE p." + owner + " = e.id)";
    }
}
