/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The detail page of a briefing.
 *
 * @param frame        the layout data.
 * @param id           the id of the briefing.
 * @param missionName  the name of the mission.
 * @param missionUrl   the page of the mission; {@code null} if the reader may not see the mission.
 * @param faction      the localised faction of the briefing.
 * @param date         the localised date and time in the zone of the reader (ADR-044).
 * @param commanderDate the date and time in the zone in which the commander entered it, with the id of the zone;
 *                     {@code null} if it is the zone of the reader or unknown.
 * @param location     the location.
 * @param maxOperatives  the number of operatives the briefing seeks; {@code null} in the narrow view.
 * @param reservedPlaces the places kept for operatives the commander adds; {@code null} in the narrow view.
 * @param openPlaces   the places that registrations of handlers can still take; {@code null} in the narrow view.
 * @param full         whether the briefing takes no further registration.
 * @param commander    the commander; {@code null} if the reader may not see it.
 * @param commanderUrl the page of the commander.
 * @param deleted      whether the briefing is deleted.
 * @param canEdit      whether the reader may change the briefing.
 * @param team         the registered operatives.
 * @param myOperatives the operatives of the reader that can be registered.
 * @param addable      the operatives of the faction of the briefing that the reader may add as commander, judge, or
 *                     admin; empty for other readers.
 * @param addableOtherFactions the operatives of other factions that the reader may add, grouped by faction; adding
 *                     one of them needs the acknowledgement of the faction mismatch.
 * @param debrief      the debrief; {@code null} if there is none or the reader may not see it.
 * @param canDebrief   whether the reader may create the debrief.
 * @param errors       the localised errors of the last action.
 * @param ced          the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 * @param canBlockHandlers whether the reader may block handlers from the briefing: the commander, a judge, or an admin
 *                     (ADR-056).
 */
public record BriefingDetailView(
        Frame frame,
        String id,
        String missionName,
        String missionUrl,
        String faction,
        String date,
        String commanderDate,
        String location,
        Integer maxOperatives,
        Integer reservedPlaces,
        Integer openPlaces,
        boolean full,
        String commander,
        String commanderUrl,
        boolean deleted,
        boolean canEdit,
        List<TeamMember> team,
        List<Option> myOperatives,
        List<Option> addable,
        List<OptionGroup> addableOtherFactions,
        DebriefSummary debrief,
        boolean canDebrief,
        List<String> errors,
        String ced,
        boolean canBlockHandlers
) {
    /**
     * @return the base URL of the briefing, the target of its actions.
     */
    public String url() {
        return frame.briefingUrl(id);
    }

    /**
     * @param tile            the participant tile.
     * @param operativeId     the id of the operative, a parameter of the actions.
     * @param canConfirm      whether the reader may confirm the registration.
     * @param needsAcknowledgement whether the operative belongs to another faction and the commander has to
     *                        acknowledge that.
     * @param canDecline      whether the reader may decline the registration.
     * @param canUnregister   whether the reader may remove the registration.
     * @param success         the localised success level of the personal rating; {@code null} if there is none or the
     *                        reader may not see it.
     * @param successText     the text of the personal rating; {@code null} like {@code success}.
     * @param declined        whether the registration is declined; the confirmation sends it back.
     */
    public record TeamMember(ParticipantView tile, String operativeId, boolean canConfirm,
                             boolean needsAcknowledgement, boolean canDecline, boolean canUnregister,
                             String success, String successText, boolean declined) {
    }

    /**
     * @param url     the page of the debrief.
     * @param success the localised success.
     * @param deleted whether the debrief is deleted.
     */
    public record DebriefSummary(String url, String success, boolean deleted) {
    }
}
