/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One briefing or report in the common list of the activities on the page of an operative or a commander. The type
 * tells briefings and reports apart, so that the UI can mark them.
 *
 * @param type         the kind of the activity.
 * @param id           the id of the briefing or report.
 * @param name         the name of the mission of the briefing, or the name of the report.
 * @param faction      the faction (tenant) of the activity.
 * @param date         the date and time of the activity.
 * @param location     the location of the gaming table of a briefing; {@code null} for a report.
 * @param status       the status of the registration of the operative; {@code null} on the page of a commander.
 * @param crossFaction {@code true} if the operative belongs to another faction than the activity; {@code false} on
 *                     the page of a commander.
 * @param success      the name of the success level: of the operative in its debrief on the page of an operative, of
 *                     the report on the page of a commander; {@code null} if there is none yet.
 * @param deleted      the deletion time of the activity; {@code null} for an active one.
 * @author klenkes74
 * @since 2.0.1
 */
public record Activity(ActivityType type, UUID id, String name, String faction, OffsetDateTime date, String location,
                       ParticipationStatus status, boolean crossFaction, String success, OffsetDateTime deleted) {
}
