/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.Map;

/**
 * The submitted fields of the debrief form. The fields of the operatives are named {@code success.<operative id>}
 * and {@code description.<operative id>}.
 *
 * @param success            the success of the mission.
 * @param description        the description of the mission.
 * @param historyEntry       the text of the history entry.
 * @param version            the version the form was opened with.
 * @param memberSuccess      the success of each operative, by operative id.
 * @param memberDescription  the description of each operative, by operative id.
 * @param ced                the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
 */
public record DebriefFormInput(
        String success,
        String description,
        String historyEntry,
        Integer version,
        Map<String, String> memberSuccess,
        Map<String, String> memberDescription,
        String ced
) {
}
