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
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Decision point -- an event of the shared campaign at which the organisers decide how the world changes and reward
 * the factions with experience points (XP, ADR-062).
 *
 * <p>Immutable; state changes return modified copies. A decision point spans one or more factions (tenants, ADR-043),
 * like a mission. Its state ({@link DecisionPointState}) follows from the clock and the rating and is never stored.
 * The missions, reports, and notes to operatives of a decision point are computed from its time window
 * [{@link #earliestStart}, {@link #target}] and its factions and are not part of this object, like its history
 * (ADR-053).</p>
 *
 * @author klenkes74
 * @since 2.1.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "name", "factions", "earliestStart", "target", "rated", "deleted"})
public class DecisionPoint {
    private final UUID id;
    /** The version of the stored decision point for optimistic locking; {@code null} for a new decision point. */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the decision point has been deleted. */
    private final OffsetDateTime deleted;

    /** The name of the decision point. */
    private final String name;
    /** The short description of the decision point. */
    private final String shortDescription;
    /** The long text: the world history of the decision point; there is no separate result text (ADR-062). */
    private final String longText;
    /** The ID of an image of the shared image function (ADR-042); {@code null} if there is none. */
    private final UUID image;
    /** The Core Earth Date (CED), a day of the game world without a time zone; {@code null} if none is stored (ADR-062). */
    private final LocalDate ced;
    /** The earliest start of the time window of the decision point, included. */
    private final OffsetDateTime earliestStart;
    /** The target time: the end of the time window, included; at this time the decision point is due. */
    private final OffsetDateTime target;
    /** The slugs of the factions (tenants) of the decision point. */
    @Singular("faction")
    private final Set<String> factions;
    /** The time of the latest rating; {@code null} while the decision point is not rated. */
    private final OffsetDateTime rated;
    /** The XP of the latest rating per faction, one entry per faction; empty while the point is not rated. */
    @Singular("award")
    private final List<FactionAward> awards;

    /**
     * Turns a draft into a new, not yet persisted decision point: a fresh id, no version, no rating, and the creation
     * time.
     *
     * @param clock the clock to read the creation time from.
     * @return the new decision point with the data of this draft.
     */
    public DecisionPoint asNew(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .id(UUID.randomUUID())
                .version(null)
                .rated(null)
                .clearAwards()
                .created(now)
                .modified(now)
                .deleted(null)
                .build();
    }

    /**
     * @param preset the CED of an object without one, usually that of the campaign (ADR-062).
     * @return this decision point with its own CED, or with the preset.
     */
    public DecisionPoint withCedOr(final LocalDate preset) {
        return ced == null ? toBuilder().ced(preset).build() : this;
    }

    /**
     * Takes the editable data of the changes: name, short description, long text, image, earliest start, target time,
     * and factions. Id, version, rating, and the lifecycle timestamps stay. Whether the factions may change is a rule
     * of the {@link DecisionPointPolicy}.
     *
     * @param changes the changed decision point.
     * @param clock   the clock to read the time of the change from.
     * @return the changed copy of this decision point.
     */
    public DecisionPoint withDetailsOf(final DecisionPoint changes, final Clock clock) {
        return toBuilder()
                .ced(changes.getCed() == null ? ced : changes.getCed())
                .name(changes.getName())
                .shortDescription(changes.getShortDescription())
                .longText(changes.getLongText())
                .image(changes.getImage())
                .earliestStart(changes.getEarliestStart())
                .target(changes.getTarget())
                .clearFactions()
                .factions(changes.getFactions())
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * Records a rating; the awards replace the awards of an earlier rating.
     *
     * @param awards the XP and the balance after the booking per faction.
     * @param clock  the clock to read the time of the rating from.
     * @return the rated copy of this decision point.
     */
    public DecisionPoint withRating(final Collection<FactionAward> awards, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().clearAwards().awards(awards).rated(now).modified(now).build();
    }

    /**
     * @param faction the slug of a faction.
     * @return the award of the faction in the latest rating, if the point is rated and the faction is one of its
     *         factions.
     */
    public Optional<FactionAward> award(final String faction) {
        return awards.stream().filter(award -> award.faction().equals(faction)).findFirst();
    }

    /**
     * @param faction the slug of a faction.
     * @return {@code true} if the decision point spans the faction.
     */
    public boolean isAssignedTo(final String faction) {
        return faction != null && factions.contains(faction);
    }

    /**
     * @param time a time, for example the end of a mission.
     * @return {@code true} if the time lies in the window [earliest start, target time], both limits included.
     */
    public boolean covers(final OffsetDateTime time) {
        return time != null && earliestStart != null && target != null
                && !time.isBefore(earliestStart) && !time.isAfter(target);
    }

    /**
     * @return {@code true} once the decision point has been rated.
     */
    public boolean isRated() {
        return rated != null;
    }

    /**
     * @param clock the clock to read the current time from.
     * @return {@code true} if the target time has been reached.
     */
    public boolean hasReachedTarget(final Clock clock) {
        return target != null && !OffsetDateTime.now(clock).isBefore(target);
    }

    /**
     * The state follows from the clock and the rating; it is never stored (ADR-062).
     *
     * @param clock the clock to read the current time from.
     * @return {@code rated} once rated, {@code due} when the target time has been reached, {@code open} otherwise.
     */
    public DecisionPointState state(final Clock clock) {
        if (isRated()) {
            return DecisionPointState.RATED;
        }
        return hasReachedTarget(clock) ? DecisionPointState.DUE : DecisionPointState.OPEN;
    }

    /**
     * @return {@code true} if every reader may see the decision point: it is rated and not deleted (ADR-062).
     */
    public boolean isPublic() {
        return isRated() && !isDeleted();
    }

    /**
     * @return {@code true} if the decision point has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * Deletes the decision point (soft delete); its rating, the XP of the factions, and its history stay.
     *
     * @param clock the clock to read the time of the deletion from.
     * @return the deleted copy of this decision point.
     */
    public DecisionPoint delete(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().deleted(now).modified(now).build();
    }

    /**
     * Restores a deleted decision point.
     *
     * @param clock the clock to read the time of the change from.
     * @return the restored copy of this decision point.
     */
    public DecisionPoint restore(final Clock clock) {
        return toBuilder().deleted(null).modified(OffsetDateTime.now(clock)).build();
    }
}
