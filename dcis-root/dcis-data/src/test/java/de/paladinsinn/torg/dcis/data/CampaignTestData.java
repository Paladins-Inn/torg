/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data;

import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DebriefSuccess;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.ReportSuccess;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Synthetic missions, briefings, debriefs, reports, and notes to operatives for the persistence tests (ADR-047). The
 * names and texts are invented; the times are fixed, so the tests are deterministic.
 */
public final class CampaignTestData {
    /** The reference time of the tests. */
    public static final OffsetDateTime BASE = OffsetDateTime.of(2026, 6, 1, 10, 0, 0, 0, ZoneOffset.UTC);

    /** A clock fixed at {@link #BASE}. */
    public static final Clock CLOCK = Clock.fixed(BASE.toInstant(), ZoneOffset.UTC);

    /** The first synthetic faction. */
    public static final String ALPHA = "syn-alpha";

    /** The second synthetic faction. */
    public static final String BETA = "syn-beta";

    /** The user profile of the synthetic organisation staff that writes the history entries of the fixtures. */
    public static final UUID ORGA = UUID.fromString("91000000-0000-4000-8000-000000000001");

    /** The user profile of the first synthetic commander. */
    public static final UUID COMMANDER = UUID.fromString("91000000-0000-4000-8000-000000000002");

    /** The user profile of the second synthetic commander. */
    public static final UUID COMMANDER_2 = UUID.fromString("91000000-0000-4000-8000-000000000003");

    /** The user profile of the first synthetic player. */
    public static final UUID PLAYER_A = UUID.fromString("91000000-0000-4000-8000-000000000004");

    /** The user profile of the second synthetic player. */
    public static final UUID PLAYER_B = UUID.fromString("91000000-0000-4000-8000-000000000005");

    /** The user profile of the third synthetic player. */
    public static final UUID PLAYER_C = UUID.fromString("91000000-0000-4000-8000-000000000006");

    /** A user profile id that no profile has; a stranger without any operative or briefing. */
    public static final UUID STRANGER = UUID.fromString("91000000-0000-4000-8000-0000000000ff");

    private CampaignTestData() {
        // fixtures only
    }

    /**
     * @param name      the name.
     * @param start     the start of the mission.
     * @param published whether the mission is published.
     * @param factions  the factions the mission is assigned to.
     * @return a new mission with an id.
     */
    public static Mission mission(final String name, final OffsetDateTime start, final boolean published,
                                  final String... factions) {
        return Mission.builder()
                .id(UUID.randomUUID())
                .created(BASE)
                .modified(BASE)
                .name(name)
                .description("Synthetic description of " + name + ".")
                .factions(List.of(factions))
                .start(start)
                .period(Period.ofMonths(3))
                .published(published)
                .successCriteria("Synthetic success.")
                .goodSuccessCriteria("Synthetic good success.")
                .outstandingSuccessCriteria("Synthetic outstanding success.")
                .build();
    }

    /**
     * @param mission   the id of the mission.
     * @param faction   the faction.
     * @param commander the id of the user profile of the commander.
     * @param date      the date of the gaming table.
     * @param team      the registrations.
     * @return a new briefing with an id.
     */
    public static Briefing briefing(final UUID mission, final String faction, final UUID commander,
                                    final OffsetDateTime date, final OperativeParticipant... team) {
        return Briefing.builder()
                .id(UUID.randomUUID())
                .created(BASE)
                .modified(BASE)
                .mission(mission)
                .faction(faction)
                .commander(commander)
                .date(date)
                .location("Synthetic table")
                .team(List.of(team))
                .build();
    }

    /**
     * @param operative the id of the operative.
     * @param status    the status of the registration.
     * @return the registration.
     */
    public static OperativeParticipant registration(final UUID operative, final ParticipationStatus status) {
        return OperativeParticipant.tentative(operative).withStatus(status);
    }

    /**
     * @param briefing the id of the briefing.
     * @param created  the creation time, which orders the debriefs.
     * @param team     the debriefs of the operatives.
     * @return a new debrief with an id.
     */
    public static Debrief debrief(final UUID briefing, final OffsetDateTime created,
                                  final OperativeDebrief... team) {
        return Debrief.builder()
                .id(UUID.randomUUID())
                .created(created)
                .modified(created)
                .briefing(briefing)
                .success(DebriefSuccess.GOOD)
                .description("Synthetic debrief.")
                .team(List.of(team))
                .build();
    }

    /**
     * @param operative the id of the operative.
     * @return the debrief of the operative.
     */
    public static OperativeDebrief operativeDebrief(final UUID operative) {
        return OperativeDebrief.builder()
                .operative(operative)
                .description("Synthetic debrief of the operative.")
                .success(DebriefSuccess.OUTSTANDING)
                .build();
    }

    /**
     * @param name      the name.
     * @param faction   the faction.
     * @param commander the id of the user profile of the commander.
     * @param note      the id of the note to operatives the report answers; may be {@code null}.
     * @param date      the date of the report.
     * @param team      the operatives.
     * @return a new report with an id.
     */
    public static Report report(final String name, final String faction, final UUID commander, final UUID note,
                                final OffsetDateTime date, final OperativeReportDebrief... team) {
        return Report.builder()
                .id(UUID.randomUUID())
                .created(BASE)
                .modified(BASE)
                .name(name)
                .faction(faction)
                .commander(commander)
                .note(note)
                .date(date)
                .success(ReportSuccess.SUCCESS)
                .team(List.of(team))
                .build();
    }

    /**
     * @param operative the id of the operative.
     * @param status    the status of the registration.
     * @return the operative of a report, without a debrief.
     */
    public static OperativeReportDebrief member(final UUID operative, final ParticipationStatus status) {
        return OperativeReportDebrief.tentative(operative).withStatus(status);
    }

    /**
     * @param name        the name.
     * @param publishDate the time the note is published.
     * @param factions    the factions the note is assigned to.
     * @return a new note with an id.
     */
    public static NoteToOperatives note(final String name, final OffsetDateTime publishDate,
                                        final String... factions) {
        return NoteToOperatives.builder()
                .id(UUID.randomUUID())
                .created(BASE)
                .modified(BASE)
                .name(name)
                .factions(List.of(factions))
                .description("Synthetic description of " + name + ".")
                .publishDate(publishDate)
                .start(publishDate)
                .period(Period.ofMonths(1))
                .build();
    }

    /**
     * @param ownerType the kind of the data object.
     * @param ownerId   the id of the data object.
     * @param creator   the id of the user profile of the creator; {@code null} for the organisation.
     * @param data      the text.
     * @return the history entry of a change.
     */
    public static HistoryEntry entry(final HistoryOwnerType ownerType, final UUID ownerId, final UUID creator,
                                     final String data) {
        return HistoryEntry.builder().ownerType(ownerType).ownerId(ownerId).creator(creator).data(data)
                .created(BASE).build();
    }
}
