/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One report of an operative, for the list of the reports on the page of the operative: the replacement of the former
 * incidents of the personnel file.
 *
 * @param report        the id of the report.
 * @param name          the name of the report.
 * @param faction       the faction (tenant) of the report.
 * @param date          the date and time of the reported mission.
 * @param reportSuccess the success level of the reported mission.
 * @param status        the status of the registration of the operative.
 * @param crossFaction  {@code true} if the operative belongs to another faction than the report.
 * @param success       the success level of the operative; {@code null} until the commander writes its debrief, or
 *                      if the caller may not see it ({@link ReportVisibility#canReadRating}).
 * @param successText   the text of the debrief about the operative; {@code null} like {@code success}.
 * @param ratingVisible {@code true} if the caller may see the personal rating of the operative: a confirmed
 *                      registration, and the commander, a manager, or the handler; it offers the arbitration.
 * @param deleted       the deletion time of the report; {@code null} for an active report.
 * @param ced           the Core Earth Date (CED), or {@code null} (ADR-062).
 * @author klenkes74
 * @since 2.0.1
 */
public record OperativeReport(UUID report, String name, String faction, OffsetDateTime date,
                              OutcomeLevel reportSuccess, ParticipationStatus status, boolean crossFaction,
                              OutcomeLevel success, String successText, boolean ratingVisible,
                              OffsetDateTime deleted, LocalDate ced) {
}
