/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public enum EntityType {
    COSM("cosm", "/cosms/"),
    GROUP("group", "/groups/"),
    PERK("perk", "/perks/"),
    SPELL("spell", "/spells/"),
    SPELL_LIST("spell-list", "/spell-lists/"),
    MIRACLE("miracle", "/miracles/"),
    MIRACLE_LIST("miracle-list", "/miracle-lists/"),
    POWER("power", "/powers/"),
    POWER_LIST("power-list", "/power-lists/"),
    THREAT("threat", "/threats/"),
    ITEM("item", "/items/"),
    VEHICLE("vehicle", "/vehicles/"),
    RACE("race", "/races/"),
    SHARD("shard", "/shards/");

    private static final Map<String, EntityType> BY_TAG = Stream.of(values())
            .collect(Collectors.toMap(EntityType::tag, Function.identity()));

    private final String tag;
    private final String urlSegment;

    EntityType(String tag, String urlSegment) {
        this.tag = tag;
        this.urlSegment = urlSegment;
    }

    /**
     * Returns the markup tag for this entity type.
     *
     * @return the markup tag
     */
    public String tag() {
        return tag;
    }

    /**
     * Returns the URL path segment for this entity type.
     *
     * @return the URL path segment
     */
    public String urlSegment() {
        return urlSegment;
    }

    /**
     * Finds an entity type by its markup tag.
     *
     * @param tag the markup tag
     * @return the matching entity type, if present
     */
    public static Optional<EntityType> fromTag(String tag) {
        return Optional.ofNullable(BY_TAG.get(tag));
    }

    /**
     * Converts a hyphenated entity identifier to its display name.
     *
     * @param entityId the entity identifier
     * @return the display name
     */
    public static String toDisplayName(String entityId) {
        String[] parts = entityId.split("-");
        var sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            String part = parts[i];
            if (!part.isEmpty()) {
                sb.append(Character.toUpperCase(part.charAt(0)));
                if (part.length() > 1) {
                    sb.append(part.substring(1));
                }
            }
        }
        return sb.toString();
    }
}
