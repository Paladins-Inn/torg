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
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

/**
 * Note to operatives (NTO) -- a campaign rumour that headquarters publishes to the handlers of the factions involved,
 * modelled on the notices to airmen of aviation.
 *
 * <p>Immutable; state changes return modified copies. A note is assigned to a set of factions (tenants, ADR-043).
 * Reports may answer a note; the reports of a note are read in a query of their own and are not part of this object,
 * like its history (ADR-053). The internal note is for {@code ORGA}, {@code JUDGE}, and {@code ADMIN} only.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "name", "factions", "publishDate", "deleted"})
public class NoteToOperatives {
    /** The period of a new note: one month. */
    public static final Period DEFAULT_PERIOD = Period.ofMonths(1);

    private final UUID id;
    /** The version of the stored note for optimistic locking; {@code null} for a new note. */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the note has been deleted. */
    private final OffsetDateTime deleted;

    /** The name of the note. */
    private final String name;
    /** The slugs of the factions (tenants) involved. */
    @Singular("faction")
    private final Set<String> factions;
    /** The rumour itself. */
    private final String description;
    /** The internal note for {@code ORGA}, {@code JUDGE}, and {@code ADMIN}. */
    private final String internalNote;
    /** The Core Earth Date (CED), a day of the game world without a time zone; {@code null} if none is stored (ADR-062). */
    private final LocalDate ced;
    /** The time the rumour is published to the handlers. */
    private final OffsetDateTime publishDate;
    /** The start of the validity of the note. */
    private final OffsetDateTime start;
    /** The period the note is valid, starting at {@link #start}. */
    @Builder.Default
    private final Period period = DEFAULT_PERIOD;
    /**
     * The title image: an uploaded image of the shared image function ({@code /images/<uuid>}, ADR-042) or an external
     * {@code https://} url; {@code null} if there is none.
     */
    private final String imageUrl;

    /**
     * Turns a draft into a new, not yet persisted note: a fresh id, no version, and the creation time.
     *
     * @param clock the clock to read the creation time from.
     * @return the new note with the data of this draft.
     */
    public NoteToOperatives asNew(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().id(UUID.randomUUID()).version(null).imageUrl(ImageUrlPolicy.canonical(imageUrl)).created(now)
                .modified(now).deleted(null).build();
    }

    /**
     * @param preset the CED of an object without one, usually that of the campaign (ADR-062).
     * @return this note with its own CED, or with the preset.
     */
    public NoteToOperatives withCedOr(final LocalDate preset) {
        return ced == null ? toBuilder().ced(preset).build() : this;
    }

    /**
     * Takes the editable data of the changes: name, description, internal note, publish date, start, period, and the
     * title image. Id, version, factions, and the lifecycle timestamps stay.
     *
     * @param changes the changed note.
     * @param clock   the clock to read the time of the change from.
     * @return the changed copy of this note.
     */
    public NoteToOperatives withDetailsOf(final NoteToOperatives changes, final Clock clock) {
        return toBuilder()
                .ced(changes.getCed() == null ? ced : changes.getCed())
                .name(changes.getName())
                .description(changes.getDescription())
                .internalNote(changes.getInternalNote())
                .publishDate(changes.getPublishDate())
                .start(changes.getStart())
                .period(changes.getPeriod())
                .imageUrl(ImageUrlPolicy.canonical(changes.getImageUrl()))
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @param factions the slugs of the factions.
     * @param clock    the clock to read the time of the change from.
     * @return a copy of this note assigned to exactly these factions.
     */
    public NoteToOperatives withFactions(final Set<String> factions, final Clock clock) {
        return toBuilder().clearFactions().factions(factions).modified(OffsetDateTime.now(clock)).build();
    }

    /**
     * @param faction the slug of a faction.
     * @return {@code true} if the note is assigned to the faction.
     */
    public boolean isAssignedTo(final String faction) {
        return faction != null && factions.contains(faction);
    }

    /**
     * @param clock the clock to read the current time from.
     * @return {@code true} if the publish date has been reached.
     */
    public boolean isPublished(final Clock clock) {
        return publishDate != null && !publishDate.isAfter(OffsetDateTime.now(clock));
    }

    /**
     * @return the end of the validity (exclusive); {@code null} if start or period is missing.
     */
    public OffsetDateTime getEnd() {
        return start == null || period == null ? null : start.plus(period);
    }

    /**
     * A note is active on a day when its validity, from {@link #getStart()} to {@link #getEnd()} (exclusive), overlaps
     * the calendar day of the time in the offset of the time. A report answers only notes that are active on the day
     * of the report. A note without start or period is never active.
     *
     * @param time a time of the day, for example the date of a report.
     * @return {@code true} if the note is valid on that day.
     */
    public boolean isActiveOn(final OffsetDateTime time) {
        OffsetDateTime end = getEnd();
        if (end == null) {
            return false;
        }
        OffsetDateTime dayStart = time.truncatedTo(ChronoUnit.DAYS);
        return start.isBefore(dayStart.plusDays(1)) && end.isAfter(dayStart);
    }

    /**
     * @return {@code true} if the note has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * Deletes the note (soft delete); its content, factions, and reports stay for a restoration.
     *
     * @param clock the clock to read the time of the deletion from.
     * @return the deleted copy of this note.
     */
    public NoteToOperatives delete(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().deleted(now).modified(now).build();
    }

    /**
     * Restores a deleted note.
     *
     * @param clock the clock to read the time of the change from.
     * @return the restored copy of this note.
     */
    public NoteToOperatives restore(final Clock clock) {
        return toBuilder().deleted(null).modified(OffsetDateTime.now(clock)).build();
    }
}
