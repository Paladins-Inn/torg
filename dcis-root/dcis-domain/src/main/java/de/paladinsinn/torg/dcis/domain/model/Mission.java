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
import java.time.Period;
import java.util.Set;
import java.util.UUID;

/**
 * Mission -- an official operation of the Torganized Play that commanders offer to the factions in briefings.
 *
 * <p>Immutable; state changes return modified copies. A mission is assigned to a set of factions (tenants, ADR-043);
 * a briefing of the mission belongs to exactly one of them. The briefings of a mission are read in a query of their
 * own and are not part of this object, like its history (ADR-053).</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "name", "factions", "start", "period", "published", "deleted"})
public class Mission {
    /** The period of a new mission: three months. */
    public static final Period DEFAULT_PERIOD = Period.ofMonths(3);

    private final UUID id;
    /** The version of the stored mission for optimistic locking; {@code null} for a new mission. */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the mission has been deleted. */
    private final OffsetDateTime deleted;

    /** The name of the mission. */
    private final String name;
    /** The description of the mission. */
    private final String description;
    /** The slugs of the factions (tenants) the mission is assigned to. */
    @Singular("faction")
    private final Set<String> factions;
    /** The Core Earth Date (CED), a day of the game world without a time zone; {@code null} if none is stored (ADR-062). */
    private final LocalDate ced;
    /** The first date the mission is available for play. */
    private final OffsetDateTime start;
    /** The period the mission is available for play, starting at {@link #start}. */
    @Builder.Default
    private final Period period = DEFAULT_PERIOD;
    /** Whether the mission is published, that is visible to everyone. */
    private final boolean published;
    /** The URL of the publication of the mission on DriveThruRPG. */
    private final String driveThruUrl;
    /** The criteria of a success. */
    private final String successCriteria;
    /** The criteria of a good success. */
    private final String goodSuccessCriteria;
    /** The criteria of an outstanding success. */
    private final String outstandingSuccessCriteria;
    /**
     * The title image: an uploaded image of the shared image function ({@code /images/<uuid>}, ADR-042) or an external
     * {@code https://} url; {@code null} if there is none.
     */
    private final String imageUrl;

    /**
     * Turns a draft into a new, not yet persisted mission: a fresh id, no version, and the creation time.
     *
     * @param clock the clock to read the creation time from.
     * @return the new mission with the data of this draft.
     */
    public Mission asNew(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .id(UUID.randomUUID())
                .version(null)
                .imageUrl(ImageUrlPolicy.canonical(imageUrl))
                .created(now)
                .modified(now)
                .deleted(null)
                .build();
    }

    /**
     * @param preset the CED of an object without one, usually that of the campaign (ADR-062).
     * @return this mission with its own CED, or with the preset.
     */
    public Mission withCedOr(final LocalDate preset) {
        return ced == null ? toBuilder().ced(preset).build() : this;
    }

    /**
     * Takes the editable data of the changes: name, description, start, period, publication, DriveThruRPG URL, the
     * success criteria, and the title image. Id, version, factions, and the lifecycle timestamps stay.
     *
     * @param changes the changed mission.
     * @param clock   the clock to read the time of the change from.
     * @return the changed copy of this mission.
     */
    public Mission withDetailsOf(final Mission changes, final Clock clock) {
        return toBuilder()
                .ced(changes.getCed() == null ? ced : changes.getCed())
                .name(changes.getName())
                .description(changes.getDescription())
                .start(changes.getStart())
                .period(changes.getPeriod())
                .published(changes.isPublished())
                .driveThruUrl(changes.getDriveThruUrl())
                .successCriteria(changes.getSuccessCriteria())
                .goodSuccessCriteria(changes.getGoodSuccessCriteria())
                .outstandingSuccessCriteria(changes.getOutstandingSuccessCriteria())
                .imageUrl(ImageUrlPolicy.canonical(changes.getImageUrl()))
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @param factions the slugs of the factions.
     * @param clock    the clock to read the time of the change from.
     * @return a copy of this mission assigned to exactly these factions.
     */
    public Mission withFactions(final Set<String> factions, final Clock clock) {
        return toBuilder()
                .clearFactions()
                .factions(factions)
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @param faction the slug of a faction.
     * @return {@code true} if the mission is assigned to the faction.
     */
    public boolean isAssignedTo(final String faction) {
        return faction != null && factions.contains(faction);
    }

    /**
     * @return the end of the period of the mission (exclusive); {@code null} if start or period is missing.
     */
    public OffsetDateTime getEnd() {
        return start == null || period == null ? null : start.plus(period);
    }

    /**
     * A mission has ended at a time when the end of its period (exclusive) has been reached. A briefing chooses only
     * missions that have not ended at the date of the briefing. A mission without start or period never ends.
     *
     * @param time the time, for example the date of a briefing.
     * @return {@code true} if the period of the mission is over at the time.
     */
    public boolean hasEndedAt(final OffsetDateTime time) {
        OffsetDateTime end = getEnd();
        return end != null && !time.isBefore(end);
    }

    /**
     * @return {@code true} if the mission has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * Deletes the mission (soft delete); its briefings, debriefs, and history stay.
     *
     * @param clock the clock to read the time of the deletion from.
     * @return the deleted copy of this mission.
     */
    public Mission delete(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().deleted(now).modified(now).build();
    }

    /**
     * Restores a deleted mission.
     *
     * @param clock the clock to read the time of the change from.
     * @return the restored copy of this mission.
     */
    public Mission restore(final Clock clock) {
        return toBuilder().deleted(null).modified(OffsetDateTime.now(clock)).build();
    }
}
