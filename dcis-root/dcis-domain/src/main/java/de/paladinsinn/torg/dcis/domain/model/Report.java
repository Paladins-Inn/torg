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
 * Report -- the account of an unplanned mission that a commander hands in to headquarters: the name, the faction, the
 * date, the success, and the team of operatives with their debriefs.
 *
 * <p>Immutable; state changes return modified copies. A report belongs to exactly one faction (tenant, ADR-043).
 * Operatives register for a report like for a briefing; operatives of another faction may register too, but only the
 * commander lets them take part. The history is read in a query of its own (ADR-053).</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "name", "faction", "date", "success", "deleted"})
public class Report {
    private final UUID id;
    /** The version of the stored report for optimistic locking; {@code null} for a new report. */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the report has been deleted. */
    private final OffsetDateTime deleted;

    /** The name of the report. */
    private final String name;
    /**
     * The id of the user profile of the commander who handed in the report, the owner of the report; {@code null} if
     * the report belongs to the organisation, for example after the pseudonymization of data without a known profile.
     */
    private final UUID commander;
    /**
     * The name of the user profile of the commander, for display only; filled when the report is read and never
     * stored with the report. {@code null} if the report has no commander or the name is unknown.
     */
    private final String commanderName;
    /** The slug of the faction (tenant) of the report. */
    private final String faction;
    /** The id of the note to operatives the report answers; {@code null} if it answers none. */
    private final UUID note;
    /** The Core Earth Date (CED), a day of the game world without a time zone; {@code null} if none is stored (ADR-062). */
    private final LocalDate ced;
    /** The date and time of the reported mission. */
    private final OffsetDateTime date;
    /** The success level of the reported mission. */
    private final OutcomeLevel success;
    /**
     * The title image: an uploaded image of the shared image function ({@code /images/<uuid>}, ADR-042) or an external
     * {@code https://} url; {@code null} if there is none.
     */
    private final String imageUrl;
    /** The operatives of the report with their registrations and debriefs, at most one entry per operative. */
    @Singular("member")
    private final Set<OperativeReportDebrief> team;

    /**
     * Turns a draft into a new, not yet persisted report: a fresh id, no version, no team, the commander, and the
     * creation time.
     *
     * @param commander the id of the user profile of the commander.
     * @param clock     the clock to read the creation time from.
     * @return the new report with name, faction, note, date, and success of this draft.
     */
    public Report asNew(final UUID commander, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .id(UUID.randomUUID())
                .version(null)
                .commander(commander)
                .commanderName(null)
                .imageUrl(ImageUrlPolicy.canonical(imageUrl))
                .clearTeam()
                .created(now)
                .modified(now)
                .deleted(null)
                .build();
    }

    /**
     * @param preset the CED of an object without one, usually that of the campaign (ADR-062).
     * @return this report with its own CED, or with the preset.
     */
    public Report withCedOr(final LocalDate preset) {
        return ced == null ? toBuilder().ced(preset).build() : this;
    }

    /**
     * Takes the editable data of the changes: name, faction, note, date, success, and the title image. Id, version,
     * commander, team, and the lifecycle timestamps stay.
     *
     * @param changes the changed report.
     * @param clock   the clock to read the time of the change from.
     * @return the changed copy of this report.
     */
    public Report withDetailsOf(final Report changes, final Clock clock) {
        return toBuilder()
                .ced(changes.getCed() == null ? ced : changes.getCed())
                .name(changes.getName())
                .faction(changes.getFaction())
                .note(changes.getNote())
                .date(changes.getDate())
                .success(changes.getSuccess())
                .imageUrl(ImageUrlPolicy.canonical(changes.getImageUrl()))
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @param operative the id of an operative.
     * @return the entry of the operative, if there is one.
     */
    public Optional<OperativeReportDebrief> member(final UUID operative) {
        return team.stream().filter(member -> member.getOperative().equals(operative)).findFirst();
    }

    /**
     * Adds the entry, or replaces the entry of the same operative.
     *
     * @param member the entry.
     * @param clock  the clock to read the time of the change from.
     * @return the changed copy of this report.
     */
    public Report withMember(final OperativeReportDebrief member, final Clock clock) {
        Set<OperativeReportDebrief> changed = new LinkedHashSet<>(team);
        changed.remove(member);
        changed.add(member);
        return toBuilder().clearTeam().team(changed).modified(OffsetDateTime.now(clock)).build();
    }

    /**
     * Removes the entry of an operative.
     *
     * @param operative the id of the operative.
     * @param clock     the clock to read the time of the change from.
     * @return the changed copy of this report.
     */
    public Report withoutMember(final UUID operative, final Clock clock) {
        return toBuilder()
                .clearTeam()
                .team(team.stream().filter(member -> !member.getOperative().equals(operative)).toList())
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @param profile the id of the user profile of a user; {@code null} for a user without a profile.
     * @return {@code true} if the user is the commander of the report. Nobody commands a report of the organisation.
     */
    public boolean isCommandedBy(final UUID profile) {
        return commander != null && commander.equals(profile);
    }

    /**
     * @return {@code true} if the report has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * Deletes the report (soft delete); its history stays.
     *
     * @param clock the clock to read the time of the deletion from.
     * @return the deleted copy of this report.
     */
    public Report delete(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().deleted(now).modified(now).build();
    }

    /**
     * Restores a deleted report.
     *
     * @param clock the clock to read the time of the change from.
     * @return the restored copy of this report.
     */
    public Report restore(final Clock clock) {
        return toBuilder().deleted(null).modified(OffsetDateTime.now(clock)).build();
    }
}
