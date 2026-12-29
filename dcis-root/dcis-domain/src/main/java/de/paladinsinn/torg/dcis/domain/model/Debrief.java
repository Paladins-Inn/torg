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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Debrief -- the outcome of the mission at one briefing: the success level, a description, and the debriefs of the
 * single operatives.
 *
 * <p>Immutable; state changes return modified copies. A briefing has at most one debrief. The debrief has no faction
 * of its own: it always belongs to the faction of its briefing (ADR-043).</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "briefing", "success", "deleted"})
public class Debrief {
    private final UUID id;
    /** The version of the stored debrief for optimistic locking; {@code null} for a new debrief. */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the debrief has been deleted. */
    private final OffsetDateTime deleted;

    /** The id of the briefing of the debrief; never changes. */
    private final UUID briefing;
    /** The Core Earth Date (CED), a day of the game world without a time zone; {@code null} if none is stored (ADR-062). */
    private final LocalDate ced;
    /** The success level of the mission. */
    private final OutcomeLevel success;
    /** A short description of the outcome of the mission. */
    private final String description;
    /** The debriefs of the single operatives, at most one per operative. */
    @Singular("operativeDebrief")
    private final Set<OperativeDebrief> team;

    /**
     * Turns a draft into a new, not yet persisted debrief of a briefing: a fresh id, no version, and the creation time.
     *
     * @param briefing the id of the briefing.
     * @param clock    the clock to read the creation time from.
     * @return the new debrief with success, description, and team of this draft.
     */
    public Debrief asNewFor(final UUID briefing, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .id(UUID.randomUUID())
                .version(null)
                .briefing(briefing)
                .created(now)
                .modified(now)
                .deleted(null)
                .build();
    }

    /**
     * @param preset the CED of an object without one, usually that of the campaign (ADR-062).
     * @return this debrief with its own CED, or with the preset.
     */
    public Debrief withCedOr(final LocalDate preset) {
        return ced == null ? toBuilder().ced(preset).build() : this;
    }

    /**
     * Takes the editable data of the changes: success, description, and team. Id, version, briefing, and the
     * lifecycle timestamps stay.
     *
     * @param changes the changed debrief.
     * @param clock   the clock to read the time of the change from.
     * @return the changed copy of this debrief.
     */
    public Debrief withDetailsOf(final Debrief changes, final Clock clock) {
        return toBuilder()
                .ced(changes.getCed() == null ? ced : changes.getCed())
                .success(changes.getSuccess())
                .description(changes.getDescription())
                .clearTeam()
                .team(changes.getTeam())
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @param operative the id of an operative.
     * @return the debrief of the operative, if there is one.
     */
    public Optional<OperativeDebrief> of(final UUID operative) {
        return team.stream().filter(entry -> entry.getOperative().equals(operative)).findFirst();
    }

    /**
     * @return {@code true} if the debrief has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * Deletes the debrief (soft delete); its briefing and mission stay unchanged.
     *
     * @param clock the clock to read the time of the deletion from.
     * @return the deleted copy of this debrief.
     */
    public Debrief delete(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().deleted(now).modified(now).build();
    }

    /**
     * Restores a deleted debrief.
     *
     * @param clock the clock to read the time of the change from.
     * @return the restored copy of this debrief.
     */
    public Debrief restore(final Clock clock) {
        return toBuilder().deleted(null).modified(OffsetDateTime.now(clock)).build();
    }
}
