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
import lombok.ToString;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Faction -- the tenant of the DCIS (ADR-043), for example the Delphi Council.
 *
 * <p>Immutable; state changes return modified copies. The slug ({@link FactionSlug}) is set at creation and never
 * changes, so the operatives keep their reference to the faction. A deleted faction keeps its slug, and no other
 * faction reuses it.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "slug", "name", "deleted"})
public final class Faction {
    private final UUID id;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the faction has been deleted. */
    private final OffsetDateTime deleted;

    /** The slug of the faction; set at creation and never changed. */
    private final String slug;
    /** The name of the faction. */
    private final String name;
    /** The public description of the faction. */
    private final String description;

    /**
     * Creates a new, not yet persisted faction.
     *
     * @param slug        the slug of the faction.
     * @param name        the name of the faction.
     * @param description the description of the faction, may be {@code null}.
     * @param clock       the clock to read the creation time from.
     * @return a new faction with a fresh id.
     */
    public static Faction newFor(final String slug, final String name, final String description, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return Faction.builder()
                .id(UUID.randomUUID())
                .slug(slug)
                .name(name)
                .description(description)
                .created(now)
                .modified(now)
                .build();
    }

    /**
     * Changes name and description; the slug stays.
     *
     * @param name        the new name.
     * @param description the new description, may be {@code null}.
     * @param clock       the clock to read the time of the change from.
     * @return the changed copy of this faction.
     */
    public Faction withDetails(final String name, final String description, final Clock clock) {
        return toBuilder()
                .name(name)
                .description(description)
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @return {@code true} if the faction has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * Deletes the faction (soft delete); the slug stays taken.
     *
     * @param clock the clock to read the time of the deletion from.
     * @return the deleted copy of this faction.
     */
    public Faction delete(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .deleted(now)
                .modified(now)
                .build();
    }
}
