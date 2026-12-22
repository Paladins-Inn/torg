/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.DebriefSuccess;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One briefing of an operative, for the list of the briefings on the page of the operative: the replacement of the
 * former personnel file of missions.
 *
 * @param briefing     the id of the briefing.
 * @param mission      the id of the mission of the briefing.
 * @param missionName  the name of the mission.
 * @param faction      the faction (tenant) of the briefing.
 * @param date         the date and time of the gaming table.
 * @param location     the location of the gaming table.
 * @param status       the status of the registration of the operative.
 * @param crossFaction {@code true} if the operative belongs to another faction than the briefing.
 * @param success      the success level of the operative in its debrief; {@code null} without a debrief of the
 *                     operative.
 * @param deleted      the deletion time of the briefing; {@code null} for an active briefing.
 * @author klenkes74
 * @since 2.0.1
 */
public record OperativeBriefing(UUID briefing, UUID mission, String missionName, String faction, OffsetDateTime date,
                                String location, ParticipationStatus status, boolean crossFaction,
                                DebriefSuccess success, OffsetDateTime deleted) {
}
