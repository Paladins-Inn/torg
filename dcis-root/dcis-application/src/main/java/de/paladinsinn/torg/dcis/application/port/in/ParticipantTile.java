/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;

import java.util.UUID;

/**
 * One registered operative of a briefing or a report, with the public data of the operative that a tile with its
 * portrait shows. The owner (user profile) of the operative is personal data and not part of it (ADR-041).
 *
 * @param operative    the id of the operative.
 * @param name         the name of the operative.
 * @param faction      the faction of the operative.
 * @param cosm         the cosm slug of the operative.
 * @param occupation   the occupation of the operative; may be {@code null}.
 * @param portraitUrl  the portrait of the operative; may be {@code null}.
 * @param clearance    the clearance level of the operative.
 * @param status       the status of the registration.
 * @param crossFaction {@code true} if the operative belongs to another faction than the briefing or report.
 * @param retired      {@code true} if the operative has been retired.
 * @author klenkes74
 * @since 2.0.1
 */
public record ParticipantTile(UUID operative, String name, String faction, String cosm, String occupation,
                                  String portraitUrl, ClearanceLevel clearance, ParticipationStatus status,
                                  boolean crossFaction, boolean retired) {
}
