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
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Briefing -- one gaming table of a mission: the commander (the game master), the date, the location, and the team of
 * registered operatives.
 *
 * <p>Immutable; state changes return modified copies. A briefing belongs to exactly one faction (tenant, ADR-043) of
 * its mission. The team holds at most one registration per operative; operatives of another faction may register
 * too. The owner of an operative and the commander each consent to its registration ({@link OperativeParticipant}).
 * The debrief of the briefing is read in a query of its own and is not part of this object, like its history
 * (ADR-053).</p>
 *
 * <p>Places: the briefing seeks {@link #maxOperatives} operatives, and the commander keeps {@link #reservedPlaces} of
 * them for operatives that the commander adds personally. Only confirmed registrations occupy a place, so the open
 * places are {@code max(0, maxOperatives - reservedPlaces - confirmed)}. A briefing without open places is full: it
 * takes no new registration and no new confirmation; only the commander fills a reserved place
 * ({@link #withAddedParticipant(OperativeParticipant, Clock)}).</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "mission", "faction", "date", "deleted"})
public class Briefing {
    /** The number of operatives a new briefing seeks. */
    public static final int DEFAULT_MAX_OPERATIVES = 5;

    private final UUID id;
    /** The version of the stored briefing for optimistic locking; {@code null} for a new briefing. */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the briefing has been deleted. */
    private final OffsetDateTime deleted;

    /** The id of the mission of the briefing; never changes. */
    private final UUID mission;
    /** The slug of the faction (tenant) of the briefing; one of the factions of the mission. */
    private final String faction;
    /**
     * The id of the user profile of the commander (game master) of the briefing; {@code null} if the briefing belongs
     * to the organisation, for example after the pseudonymization of data without a known profile.
     */
    private final UUID commander;
    /**
     * The name of the user profile of the commander, for display only; filled when the briefing is read and never
     * stored with the briefing. {@code null} if the briefing has no commander or the name is unknown.
     */
    private final String commanderName;
    /** The Core Earth Date (CED), a day of the game world without a time zone; {@code null} if none is stored (ADR-062). */
    private final LocalDate ced;
    /** The date and time of the gaming table, stored in UTC. */
    private final OffsetDateTime date;
    /**
     * The IANA id of the time zone in which the commander entered the date, for example {@code Europe/Berlin}
     * (ADR-044); {@value TimeZoneIds#UTC} if not set. It keeps the meant local time of the commander and is shown as
     * additional information; every reader sees the date in the own zone.
     */
    private final String timeZone;
    /** The location of the gaming table. */
    private final String location;
    /** The number of operatives the briefing seeks; {@value #DEFAULT_MAX_OPERATIVES} unless set. */
    @Builder.Default
    private final int maxOperatives = DEFAULT_MAX_OPERATIVES;
    /** The number of places the commander keeps for operatives the commander adds personally; none unless set. */
    @Builder.Default
    private final int reservedPlaces = 0;
    /** The registrations of the operatives, at most one per operative. */
    @Singular("participant")
    private final Set<OperativeParticipant> team;

    /**
     * Turns a draft into a new, not yet persisted briefing: a fresh id, no version, no team, the commander, and the
     * creation time.
     *
     * @param commander the id of the user profile of the commander.
     * @param clock     the clock to read the creation time from.
     * @return the new briefing with mission, faction, date, and location of this draft.
     */
    public Briefing asNew(final UUID commander, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .id(UUID.randomUUID())
                .version(null)
                .commander(commander)
                .commanderName(null)
                .clearTeam()
                .created(now)
                .modified(now)
                .deleted(null)
                .build();
    }

    /**
     * @return the IANA id of the time zone in which the commander entered the date; {@value TimeZoneIds#UTC} if none
     *         is set.
     */
    public String getTimeZone() {
        return timeZone == null ? TimeZoneIds.UTC : timeZone;
    }

    /**
     * @param preset the CED of an object without one, usually that of the campaign (ADR-062).
     * @return this briefing with its own CED, or with the preset.
     */
    public Briefing withCedOr(final LocalDate preset) {
        return ced == null ? toBuilder().ced(preset).build() : this;
    }

    /**
     * Takes the editable data of the changes: faction, date, time zone, location, the number of operatives sought, and
     * the number of reserved places. Changes without time zone keep the stored one, for example a change by the REST
     * API, which knows no zone. Id, version, mission, commander, team, and the lifecycle timestamps stay.
     *
     * @param changes the changed briefing.
     * @param clock   the clock to read the time of the change from.
     * @return the changed copy of this briefing.
     */
    public Briefing withDetailsOf(final Briefing changes, final Clock clock) {
        return toBuilder()
                .ced(changes.getCed() == null ? ced : changes.getCed())
                .faction(changes.getFaction())
                .date(changes.getDate())
                .timeZone(changes.timeZone == null ? timeZone : changes.timeZone)
                .location(changes.getLocation())
                .maxOperatives(changes.getMaxOperatives())
                .reservedPlaces(changes.getReservedPlaces())
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @param operative the id of an operative.
     * @return the registration of the operative, if there is one.
     */
    public Optional<OperativeParticipant> participant(final UUID operative) {
        return team.stream().filter(participant -> participant.getOperative().equals(operative)).findFirst();
    }

    /**
     * Adds the registration, or replaces the registration of the same operative.
     *
     * @param participant the registration.
     * @param clock       the clock to read the time of the change from.
     * @return the changed copy of this briefing.
     */
    public Briefing withParticipant(final OperativeParticipant participant, final Clock clock) {
        Set<OperativeParticipant> changed = new LinkedHashSet<>(team);
        changed.remove(participant);
        changed.add(participant);
        return toBuilder().clearTeam().team(changed).modified(OffsetDateTime.now(clock)).build();
    }

    /**
     * Adds an operative personally, the way of the commander to fill a place: the registration gets the consent of the
     * commander, and one reserved place, if there is one, is used up at once, also while the registration still waits
     * for the consent of the owner. The caller builds the registration and checks before that the operative may take
     * a place ({@link #reservedPlaces} or {@link #openPlaces()}).
     *
     * @param participant the registration of the operative with the consent of the commander.
     * @param clock       the clock to read the time of the change from.
     * @return the changed copy of this briefing.
     */
    public Briefing withAddedParticipant(final OperativeParticipant participant, final Clock clock) {
        return withParticipant(participant, clock).toBuilder()
                .reservedPlaces(Math.max(0, reservedPlaces - 1))
                .build();
    }

    /**
     * @return the number of confirmed registrations; only they occupy a place.
     */
    public int confirmedCount() {
        return (int) team.stream().filter(participant -> participant.getStatus() == ParticipationStatus.CONFIRMED)
                .count();
    }

    /**
     * @return the places that registrations of handlers can still take: {@code max(0, maxOperatives - reservedPlaces -
     *         confirmedCount())}.
     */
    public int openPlaces() {
        return Math.max(0, maxOperatives - reservedPlaces - confirmedCount());
    }

    /**
     * @return {@code true} if the briefing has no open place: it takes no new registration and no new confirmation.
     */
    public boolean isFull() {
        return openPlaces() == 0;
    }

    /**
     * Removes the registration of an operative.
     *
     * @param operative the id of the operative.
     * @param clock     the clock to read the time of the change from.
     * @return the changed copy of this briefing.
     */
    public Briefing withoutParticipant(final UUID operative, final Clock clock) {
        return toBuilder()
                .clearTeam()
                .team(team.stream().filter(participant -> !participant.getOperative().equals(operative)).toList())
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @param profile the id of the user profile of a user; {@code null} for a user without a profile.
     * @return {@code true} if the user is the commander of the briefing. Nobody commands a briefing of the organisation.
     */
    public boolean isCommandedBy(final UUID profile) {
        return commander != null && commander.equals(profile);
    }

    /**
     * @return {@code true} if the briefing has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * Deletes the briefing (soft delete); its debrief and history stay.
     *
     * @param clock the clock to read the time of the deletion from.
     * @return the deleted copy of this briefing.
     */
    public Briefing delete(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().deleted(now).modified(now).build();
    }

    /**
     * Restores a deleted briefing.
     *
     * @param clock the clock to read the time of the change from.
     * @return the restored copy of this briefing.
     */
    public Briefing restore(final Clock clock) {
        return toBuilder().deleted(null).modified(OffsetDateTime.now(clock)).build();
    }
}
