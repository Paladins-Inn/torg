/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The narrow view of a briefing or a report that a handler needs to register an operative for it, before the handler
 * may read the briefing or the report (faction-participation). It holds no team, no debrief, no success, and no
 * details of a note to operatives.
 *
 * @param type      the kind of the activity: a briefing or a report.
 * @param id        the id of the briefing or report.
 * @param name      the name of the mission of the briefing, or the name of the report.
 * @param faction   the faction (tenant) of the activity; an operative of another faction registers tentatively and
 *                  needs the approval of the commander.
 * @param date      the date and time of the activity.
 * @param location  the location of the gaming table of a briefing; {@code null} for a report.
 * @param commander the user profile of the commander, only if the caller may see it and the entry has one (BriefingVisibility,
 *                  ReportVisibility); {@code null} otherwise.
 * @param ced       the Core Earth Date (CED), or {@code null} (ADR-062).
 * @author klenkes74
 * @since 2.0.1
 */
public record RegistrationView(ActivityType type, UUID id, String name, String faction, OffsetDateTime date,
                               String location, ProfileName commander, LocalDate ced) {
}
