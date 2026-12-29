/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Singular;
import lombok.ToString;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * The campaign of the Possibility Wars (ADR-062): its current Core Earth Date (CED) and the factions on both sides. There is
 * exactly one campaign; a data load brings it.
 *
 * <p>The CED is a day of the game world. It has neither a time nor a time zone, so nothing converts it.</p>
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "slug", "name", "ced", "deleted"})
public class Campaign {
    /** The day on which the Possibility Wars start; the CED of a campaign that nobody has changed yet. */
    public static final LocalDate START = LocalDate.of(2017, 4, 2);

    private final UUID id;
    /** The version for optimistic locking; {@code null} for a new campaign. */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    private final OffsetDateTime deleted;
    /** The slug; never changed. */
    private final String slug;
    private final String name;
    /** The short description; {@code null} for none. */
    private final String shortDescription;
    /** The current Core Earth Date. */
    private final LocalDate ced;
    /** The slugs of the factions of the heroes. */
    @Singular("heroFaction")
    private final Set<String> heroFactions;
    /** The slugs of the factions of the villains; no faction is on both sides. */
    @Singular("villainFaction")
    private final Set<String> villainFactions;

    /**
     * Takes over the editable fields; the slug stays.
     *
     * @param changes the campaign with the new values.
     * @param clock   the clock to read the time of the change from.
     * @return the changed copy.
     */
    public Campaign withDetailsOf(final Campaign changes, final Clock clock) {
        return toBuilder()
                .name(changes.getName())
                .shortDescription(changes.getShortDescription())
                .ced(changes.getCed())
                .clearHeroFactions().heroFactions(changes.getHeroFactions())
                .clearVillainFactions().villainFactions(changes.getVillainFactions())
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @param faction the slug of a faction.
     * @return {@code true} if the faction is on one of the sides.
     */
    public boolean names(final String faction) {
        return heroFactions.contains(faction) || villainFactions.contains(faction);
    }

    /**
     * @return {@code true} if the campaign has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }
}
