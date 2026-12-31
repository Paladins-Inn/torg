/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import de.paladinsinn.torg.codex.domain.markup.EntityType;

import java.util.*;
import java.util.stream.Stream;

/**
 * Unified enumeration of all 18 Torg Codex catalog areas: the 15 product-bound areas ({@link EntityType})
 * plus the 3 public-reference-shaped areas ({@code PUBLICATIONS}, {@code TAGS}, {@code DECKS}). Articles are
 * no catalog area; they ship as Markdown files with the application (ADR-045).
 *
 * <p>{@link EntityType} stays dedicated to the 15 product-bound areas so existing DRM architecture
 * invariants (ArchUnit A3) remain untouched. {@code DECKS} is ownership-gated like the product-bound
 * areas, but through a deck-local {@code de.paladinsinn.torg.codex.domain.deck.DeckAccessPolicy}
 * rather than {@code EntityType}/{@code CatalogAccessPolicy}, because a deck is not a
 * {@code ProductBoundEntry} (ADR-032); {@link #isProductBound()} is therefore {@code false} for
 * {@code DECKS} even though its content is gated.
 */
public enum CatalogArea {
    RACE(new AreaPath("races", Set.of(), "race"),
            new AreaPresentation("Races", "Race", "Playable species and character heritages across the Possibility Wars.",
                    NavigationSection.STORM_KNIGHTS, "bi-people"),
            EntityType.RACE, null),
    PERK(new AreaPath("perks", Set.of(), "perk"),
            new AreaPresentation("Perks", "Perk", "Special abilities, edges, and advantages available to Storm Knights.",
                    NavigationSection.STORM_KNIGHTS, "bi-stars"),
            EntityType.PERK, null),
    PERK_GROUP(new AreaPath("groups", Set.of("perk-groups"), "group"),
            new AreaPresentation("Perk Groups", "Perk Group", "Perk categories and group rules governing perk selection.",
                    NavigationSection.STORM_KNIGHTS, "bi-collection"),
            EntityType.GROUP, GroupingDimension.PERK_GROUP),
    SPELL(new AreaPath("spells", Set.of(), "spell"),
            new AreaPresentation("Spells", "Spell", "Arcane spells with axioms, skill requirements, and casting statistics.",
                    NavigationSection.STORM_KNIGHTS, "bi-magic"),
            EntityType.SPELL, null),
    SPELL_LIST(new AreaPath("spell-lists", Set.of(), "spell-list"),
            new AreaPresentation("Spell Lists", "Spell List", "Tradition and cosm spell lists unlocking arcane magic.",
                    NavigationSection.STORM_KNIGHTS, "bi-journal-bookmark"),
            EntityType.SPELL_LIST, GroupingDimension.SPELL_LIST),
    MIRACLE(new AreaPath("miracles", Set.of(), "miracle"),
            new AreaPresentation("Miracles", "Miracle", "Faith-driven miracles invoked across realms.",
                    NavigationSection.STORM_KNIGHTS, "bi-sun"),
            EntityType.MIRACLE, null),
    MIRACLE_LIST(new AreaPath("miracle-lists", Set.of(), "miracle-list"),
            new AreaPresentation("Miracle Lists", "Miracle List", "Faith traditions and miracle collections.",
                    NavigationSection.STORM_KNIGHTS, "bi-journal-plus"),
            EntityType.MIRACLE_LIST, GroupingDimension.MIRACLE_LIST),
    POWER(new AreaPath("powers", Set.of(), "power"),
            new AreaPresentation("Psionics", "Power", "Psionic and pulp powers with enhancements and limitations.",
                    NavigationSection.STORM_KNIGHTS, "bi-lightning-charge"),
            EntityType.POWER, null),
    POWER_LIST(new AreaPath("power-lists", Set.of(), "power-list"),
            new AreaPresentation("Power Lists", "Power List", "Psionic disciplines and pulp power lists.",
                    NavigationSection.STORM_KNIGHTS, "bi-journal-code"),
            EntityType.POWER_LIST, GroupingDimension.POWER_LIST),
    ITEM(new AreaPath("items", Set.of(), "item"),
            new AreaPresentation("Items & Gear", "Item", "General gear, armor, melee and ranged weapons, cyberware, and occultech.",
                    NavigationSection.GEAR_AND_VEHICLES, "bi-shield-shaded"),
            EntityType.ITEM, null),
    VEHICLE(new AreaPath("vehicles", Set.of(), "vehicle"),
            new AreaPresentation("Vehicles", "Vehicle", "Ground, air, and water vehicles with speed, toughness, and weaponry.",
                    NavigationSection.GEAR_AND_VEHICLES, "bi-truck-front"),
            EntityType.VEHICLE, null),
    COSM(new AreaPath("cosms", Set.of(), "cosm"),
            new AreaPresentation("Cosms", "Cosm", "Invading realities, axioms, and world laws.",
                    NavigationSection.GAME_MASTER, "bi-globe2"),
            EntityType.COSM, null),
    SHARD(new AreaPath("shards", Set.of(), "shard"),
            new AreaPresentation("Eternity Shards", "Eternity Shard", "Powerful artifacts of Possibility energy.",
                    NavigationSection.GAME_MASTER, "bi-gem"),
            EntityType.SHARD, null),
    THREAT(new AreaPath("threats", Set.of(), "threat"),
            new AreaPresentation("Threats", "Threat", "Adversaries, creatures, and NPCs with full game statistics.",
                    NavigationSection.GAME_MASTER, "bi-exclamation-octagon"),
            EntityType.THREAT, null),
    PUBLICATION(new AreaPath("publications", Set.of(), "publication"),
            new AreaPresentation("Publications", "Publication", "Official and Infiniverse sourcebooks and supplements.",
                    NavigationSection.REFERENCE, "bi-book"),
            null, null),
    TAG(new AreaPath("tags", Set.of(), "tag"),
            new AreaPresentation("Tags", "Tag", "Hierarchical categorization tags across codex entries.",
                    NavigationSection.REFERENCE, "bi-tags"),
            null, GroupingDimension.TAG),
    DECK(new AreaPath("decks", Set.of(), "deck"),
            new AreaPresentation("Card Decks", "Card Deck",
                    "Cosm, drama, destiny, magic item, cyberware, and booster card decks.",
                    NavigationSection.GAME_MASTER, "bi-collection-fill"),
            null, null),
    // The last constant: the editorial writer locks an area by its ordinal, so older instances keep their locks.
    FACTION(new AreaPath("factions", Set.of(), "faction"),
            new AreaPresentation("Factions", "Faction", "Powers and organizations that fight in the Possibility Wars.",
                    NavigationSection.GAME_MASTER, "bi-flag"),
            EntityType.FACTION, null);

    private record AreaPath(String slug, Set<String> aliases, String singularTag) {
    }

    private record AreaPresentation(
            String displayName,
            String singularName,
            String description,
            NavigationSection section,
            String icon) {
    }

    private static final Map<String, CatalogArea> BY_PATH;
    private static final Map<EntityType, CatalogArea> BY_ENTITY_TYPE;

    static {
        Map<String, CatalogArea> byPath = new HashMap<>();
        Map<EntityType, CatalogArea> byEntity = new EnumMap<>(EntityType.class);
        for (CatalogArea area : values()) {
            byPath.put(area.slug, area);
            for (String alias : area.aliases) {
                byPath.put(alias, area);
            }
            if (area.entityType != null) {
                byEntity.put(area.entityType, area);
            }
        }
        BY_PATH = Map.copyOf(byPath);
        BY_ENTITY_TYPE = Collections.unmodifiableMap(byEntity);
    }

    private final String slug;
    private final Set<String> aliases;
    private final String singularTag;
    private final String displayName;
    private final String singularName;
    private final String description;
    private final NavigationSection section;
    private final String icon;
    private final EntityType entityType;
    private final GroupingDimension selfGrouping;

    // Explicit constructor: it unpacks the path and presentation values and copies the aliases, which Lombok cannot express.
    CatalogArea(
            final AreaPath path,
            final AreaPresentation presentation,
            final EntityType entityType,
            final GroupingDimension selfGrouping) {
        this.slug = path.slug();
        this.aliases = Set.copyOf(path.aliases());
        this.singularTag = path.singularTag();
        this.displayName = presentation.displayName();
        this.singularName = presentation.singularName();
        this.description = presentation.description();
        this.section = presentation.section();
        this.icon = presentation.icon();
        this.entityType = entityType;
        this.selfGrouping = selfGrouping;
    }

    public String slug() {
        return slug;
    }

    public Set<String> aliases() {
        return aliases;
    }

    public String singularTag() {
        return singularTag;
    }

    /**
     * Returns the name of the area in the events for other systems (ADR-003): the second word of the routing key, for
     * example {@code spell-list} in {@code torg-codex.spell-list.updated}. It is the singular tag, except
     * {@code perk-group} for the perk groups, whose tag is {@code group}.
     *
     * @return the name of the area in the events
     */
    public String eventName() {
        return this == PERK_GROUP ? "perk-group" : singularTag;
    }

    public String displayName() {
        return displayName;
    }

    public String singularName() {
        return singularName;
    }

    public String description() {
        return description;
    }

    public NavigationSection section() {
        return section;
    }

    public String icon() {
        return icon;
    }

    public boolean isProductBound() {
        return entityType != null;
    }

    /**
     * Tells whether editors can delete an entry of this area (ADR-025). Only factions can be deleted, as a soft delete.
     *
     * @return {@code true} for factions
     */
    public boolean isDeletable() {
        return this == FACTION;
    }

    public Optional<EntityType> productBoundType() {
        return Optional.ofNullable(entityType);
    }

    public Optional<GroupingDimension> selfGroupingDimension() {
        return Optional.ofNullable(selfGrouping);
    }

    /**
     * Returns the area of the members of a list area: spells for spell lists, miracles for miracle lists, powers for
     * power lists, and perks for perk groups. The members of one list are the entries of the member area that match
     * the list in {@link #selfGroupingDimension()}. Tags group entries of several areas and therefore have no member
     * area.
     *
     * @return the member area, or {@link Optional#empty()} when the area is no list area
     */
    public Optional<CatalogArea> memberArea() {
        return switch (this) {
            case SPELL_LIST -> Optional.of(SPELL);
            case MIRACLE_LIST -> Optional.of(MIRACLE);
            case POWER_LIST -> Optional.of(POWER);
            case PERK_GROUP -> Optional.of(PERK);
            default -> Optional.empty();
        };
    }

    public String canonicalPath() {
        return "/" + slug;
    }

    public String detailPath(final String entrySlug) {
        return "/" + slug + "/" + entrySlug;
    }

    /**
     * Resolves a URL path segment (canonical or alias) to its {@link CatalogArea}.
     * Only slugs and aliases resolve; the web adapter registers exactly these as reader routes, so other top-level
     * paths such as {@code admin} or {@code api} never reach the catalog.
     *
     * @param segment the single URL path segment
     * @return the matching catalog area, if any
     */
    public static Optional<CatalogArea> fromPathSegment(final String segment) {
        if (segment == null || segment.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_PATH.get(segment.trim().toLowerCase(Locale.ROOT)));
    }

    /**
     * Returns {@code true} when {@code segment} is a non-canonical alias path (e.g. {@code perk-groups})
     * that should redirect to {@link #canonicalPath()}.
     *
     * @param segment the URL path segment
     * @return whether the segment is an alias
     */
    public boolean isAliasPath(final String segment) {
        return segment != null && aliases.contains(segment.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Maps a product-bound {@link EntityType} to its {@link CatalogArea}.
     *
     * @param type the product-bound entity type
     * @return the corresponding catalog area
     */
    public static CatalogArea fromEntityType(final EntityType type) {
        CatalogArea area = BY_ENTITY_TYPE.get(type);
        if (area == null) {
            throw new IllegalArgumentException("Unmapped EntityType: " + type);
        }
        return area;
    }

    /**
     * Returns all catalog areas belonging to the given navigation section in display order.
     *
     * @param section the navigation section
     * @return ordered list of areas
     */
    public static List<CatalogArea> bySection(final NavigationSection section) {
        return Stream.of(values())
                .filter(area -> area.section == section)
                .toList();
    }
}
