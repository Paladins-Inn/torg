/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;

import java.time.LocalDate;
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
 *                     operative or if the caller may not see it ({@link BriefingVisibility#canReadRating}).
 * @param successText  the text of the debrief about the operative; {@code null} like {@code success}.
 * @param debrief      the id of the active debrief of the briefing if the caller may see the personal rating of the
 *                     operative; it offers the arbitration. {@code null} otherwise.
 * @param deleted      the deletion time of the briefing; {@code null} for an active briefing.
 * @param ced          the Core Earth Date (CED), or {@code null} (ADR-062).
 * @author klenkes74
 * @since 2.0.1
 */
public record OperativeBriefing(UUID briefing, UUID mission, String missionName, String faction, OffsetDateTime date,
                                String location, ParticipationStatus status, boolean crossFaction,
                                OutcomeLevel success, String successText, UUID debrief,
                                OffsetDateTime deleted, LocalDate ced) {
}
