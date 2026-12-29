/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

import java.util.List;

/**
 * The detail page of a mission.
 *
 * @param frame              the layout data.
 * @param id                 the id of the mission.
 * @param name               the name.
 * @param description        the description.
 * @param start              the localised start.
 * @param end                the localised end (start plus period).
 * @param period             the period as ISO 8601 text.
 * @param published          whether the mission is published.
 * @param driveThruUrl       the DriveThruRPG URL; may be {@code null}.
 * @param successCriteria    the criteria of a success.
 * @param goodSuccessCriteria the criteria of a good success.
 * @param outstandingSuccessCriteria the criteria of an outstanding success.
 * @param factions           the localised names of the assigned factions, joined.
 * @param deleted            whether the mission is deleted.
 * @param canEdit            whether the reader may change the mission.
 * @param canDelete          whether the reader may delete the mission: {@code ORGA} and {@code ADMIN} only.
 * @param canAssign          whether the reader may assign factions.
 * @param canCreateBriefing  whether the reader may create a briefing for the mission.
 * @param signedIn           whether the reader is signed in; briefings are shown to signed in readers only.
 * @param briefings          the briefings of the mission, with the switch to their calendar.
 * @param operatives         the confirmed operatives of the mission.
 * @param commanders         the commanders of the mission.
 * @param assignableFactions the factions that are not assigned yet.
 * @param errors             the localised errors of the last action.
 * @param image              the title image as the browser loads it; {@code null} if there is none.
 * @param ced                the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record MissionDetailView(
        Frame frame,
        String id,
        String name,
        String description,
        String start,
        String end,
        String period,
        boolean published,
        String driveThruUrl,
        String successCriteria,
        String goodSuccessCriteria,
        String outstandingSuccessCriteria,
        String factions,
        boolean deleted,
        boolean canEdit,
        boolean canDelete,
        boolean canAssign,
        boolean canCreateBriefing,
        boolean signedIn,
        MissionBriefingsView briefings,
        List<ParticipantView> operatives,
        List<Link> commanders,
        List<Option> assignableFactions,
        List<String> errors,
        FramedImage image,
        String ced
) {
    /**
     * @return the base URL of the mission, the target of its actions.
     */
    public String url() {
        return frame.missionUrl(id);
    }
}
