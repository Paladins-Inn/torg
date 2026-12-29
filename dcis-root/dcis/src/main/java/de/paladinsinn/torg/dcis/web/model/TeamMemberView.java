/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * An operative of the team of a report: its tile with image, the state of the registration, the debrief, and the
 * actions the reader may use.
 *
 * @param id             the id of the operative.
 * @param tile           the tile with image, the same as in a briefing.
 * @param status         the status of the registration as text for the actions.
 * @param mismatchNote   the translated note on the faction mismatch; {@code null} for none.
 * @param canConfirm     whether the reader may confirm the registration.
 * @param canDecline     whether the reader may decline the registration.
 * @param canUnregister  whether the reader may remove the registration.
 * @param canDebrief     whether the reader may write the debrief.
 * @param debriefVisible whether the reader sees the debrief.
 * @param description    the debrief description; {@code null} for none.
 * @param success        the translated debrief success; {@code null} for none.
 * @param successes      the success states for the debrief form, with the stored one selected.
 * @param actionUrl      the base of the action URLs.
 * @param declined       whether the registration is declined; the confirmation sends it back.
 */
public record TeamMemberView(
        String id,
        ParticipantView tile,
        String status,
        String mismatchNote,
        boolean canConfirm,
        boolean canDecline,
        boolean canUnregister,
        boolean canDebrief,
        boolean debriefVisible,
        String description,
        String success,
        List<Option> successes,
        String actionUrl,
        boolean declined
) {
}
