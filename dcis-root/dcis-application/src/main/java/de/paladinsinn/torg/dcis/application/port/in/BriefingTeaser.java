/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The public teaser of a briefing with open places on the bulletin board ({@link BulletinBoardQuery}): only the data
 * that anybody may see. The commander, the team, and the internal data of the mission are not part of it.
 *
 * @param id          the id of the briefing.
 * @param missionName the name of the mission of the briefing; {@code null} if the mission is unknown.
 * @param date        the date and time of the gaming table.
 * @param location    the location of the gaming table; {@code null} for an anonymous caller.
 * @param openPlaces  the open places of the briefing ({@code Briefing#openPlaces()}).
 * @author klenkes74
 * @since 2.1.1
 */
public record BriefingTeaser(UUID id, String missionName, OffsetDateTime date, String location, int openPlaces) {
}
