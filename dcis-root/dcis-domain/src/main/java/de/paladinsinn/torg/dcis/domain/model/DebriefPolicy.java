/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;

/**
 * DCIS rule for the data of a debrief.
 *
 * <p>Briefing and success are mandatory, and the description has 1 to {@value #TEXT_MAX_LENGTH} characters. Every
 * debrief of an operative names the operative and has a success and a description of 1 to {@value #TEXT_MAX_LENGTH}
 * characters; its field is {@code team[<operative id>].<field>}. Whether the operatives took part in the briefing is
 * checked by the use case. Validated in the use case per constitution §I.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class DebriefPolicy {
    /** Maximum length of the descriptions. */
    public static final int TEXT_MAX_LENGTH = 5000;

    /**
     * @param debrief the debrief to check.
     * @return the violations found as translatable codes; empty if the debrief is valid.
     */
    public List<Violation> violationsOf(final Debrief debrief) {
        List<Violation> result = new ArrayList<>();
        if (debrief.getBriefing() == null) {
            result.add(Violation.of("briefing", Violation.REQUIRED));
        }
        if (debrief.getSuccess() == null) {
            result.add(Violation.of("success", Violation.REQUIRED));
        }
        text(result, "description", debrief.getDescription());

        for (OperativeDebrief entry : debrief.getTeam()) {
            String field = "team[" + entry.getOperative() + "]";
            if (entry.getOperative() == null) {
                result.add(Violation.of(field + ".operative", Violation.REQUIRED));
            }
            if (entry.getSuccess() == null) {
                result.add(Violation.of(field + ".success", Violation.REQUIRED));
            }
            text(result, field + ".description", entry.getDescription());
        }
        return List.copyOf(result);
    }

    private static void text(final List<Violation> result, final String field, final String value) {
        if (value == null || value.isBlank()) {
            result.add(Violation.of(field, Violation.REQUIRED));
        } else if (value.length() > TEXT_MAX_LENGTH) {
            result.add(Violation.of(field, Violation.LENGTH, 1, TEXT_MAX_LENGTH));
        }
    }
}
