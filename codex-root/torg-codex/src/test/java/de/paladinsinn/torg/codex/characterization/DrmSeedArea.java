/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.characterization;

import java.util.UUID;

/**
 * The 15 product-bound catalog areas as seeded by {@code sql/catalog-drm-seed.sql} (feature 005).
 *
 * <p>Every area has four entries: {@link Variant#CORE} ({@code core-rulebook}),
 * {@link Variant#AYSLE} ({@code sourcebook-aysle} and {@code drm-third-product}),
 * {@link Variant#THIRD} ({@code drm-third-product} only) and {@link Variant#UNASSIGNED} (no
 * product). Cosm-filterable entries belong to the cosm {@value #COSM}.
 */
public enum DrmSeedArea {
    COSMS(0x1, "cosms", "cosm", false),
    ITEMS(0x2, "items", "item", true),
    MIRACLES(0x3, "miracles", "miracle", false),
    MIRACLE_LISTS(0x4, "miracle-lists", "miracle-list", true),
    PERKS(0x5, "perks", "perk", true),
    PERK_GROUPS(0x6, "perk-groups", "group", false),
    POWERS(0x7, "powers", "power", false),
    POWER_LISTS(0x8, "power-lists", "power-list", true),
    RACES(0x9, "races", "race", false),
    SHARDS(0xa, "shards", "shard", true),
    SPELLS(0xb, "spells", "spell", false),
    SPELL_LISTS(0xc, "spell-lists", "spell-list", true),
    THREATS(0xd, "threats", "threat", true),
    VEHICLES(0xe, "vehicles", "vehicle", true),
    FACTIONS(0x10, "factions", "faction", true);

    /** The cosm slug of every cosm-filterable seeded entry. */
    public static final String COSM = "drm-cosm";

    /** The file-based test article {@code articles/drm-article.md} with a core-gated passage (ADR-045). */
    public static final UUID ARTICLE = UUID.fromString("d7a00000-000f-4000-8000-000000000001");

    /** The core item referencing the product-less cosm {@code drm-cosm-unassigned}. */
    public static final UUID ITEM_WITH_UNASSIGNED_COSM = UUID.fromString("d7a00000-0002-4000-8000-000000000005");

    /** The publication of {@code sourcebook-aysle} in the synthetic base data of {@code codex-data-test}. */
    public static final UUID AYSLE_PUBLICATION = UUID.fromString("5e000000-0001-4000-8000-000000000002");

    /** The title of the publication of {@code sourcebook-aysle} in the synthetic base data. */
    public static final String AYSLE_PUBLICATION_TITLE = "SYN Aysle Sourcebook";

    /** Text only rendered for owners of the free tier. */
    public static final String CORE_PASSAGE = "DRM-CORE-PASSAGE";

    /** Text only rendered for callers not owning the free tier. */
    public static final String UPSELL_PASSAGE = "DRM-UPSELL-PASSAGE";

    /** Text only rendered for owners of {@code sourcebook-aysle}. */
    public static final String AYSLE_OWNER_PASSAGE = "DRM-AYSLE-OWNER-ONLY";

    /** Text only rendered for callers not owning {@code sourcebook-aysle}. */
    public static final String AYSLE_TEASER_PASSAGE = "DRM-AYSLE-TEASER";

    private final int index;
    private final String collection;
    private final String tag;
    private final boolean cosmFilter;

    DrmSeedArea(int index, String collection, String tag, boolean cosmFilter) {
        this.index = index;
        this.collection = collection;
        this.tag = tag;
        this.cosmFilter = cosmFilter;
    }

    /** The seeded entry variants. */
    public enum Variant {
        CORE(1, "Core"),
        AYSLE(2, "Aysle"),
        THIRD(3, "Third"),
        UNASSIGNED(4, "Unassigned");

        private final int number;
        private final String label;

        Variant(int number, String label) {
            this.number = number;
            this.label = label;
        }
    }

    public String path() {
        return "/api/" + collection;
    }

    public String collection() {
        return collection;
    }

    public String tag() {
        return tag;
    }

    public boolean cosmFilter() {
        return cosmFilter;
    }

    public UUID id(Variant variant) {
        return UUID.fromString("d7a00000-%04x-4000-8000-%012x".formatted(index, variant.number));
    }

    public String name(Variant variant) {
        return "DRM-" + tag + "-" + variant.label;
    }

    public String detailPath(Variant variant) {
        return path() + "/" + id(variant);
    }
}
