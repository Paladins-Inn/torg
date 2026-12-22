/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;

/**
 * DCIS rule for the data of a report.
 *
 * <p>The name has 1 to {@value #NAME_MAX_LENGTH} characters. Faction, date, and success are mandatory. The commander
 * is optional: a report without commander belongs to the organisation; the use case makes the caller the commander of
 * a new report. The description of an operative has at most {@value #TEXT_MAX_LENGTH} characters; the debrief of an
 * operative is written after its registration, so description and success of an entry are optional here, and the use
 * case that writes the debrief requires both. The optional title image follows {@link ImageUrlPolicy} (code
 * {@link Violation#IMAGE_URL}). Whether the faction exists is checked by the use case. Validated in the use case per
 * constitution §I.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class ReportPolicy {
    /** Maximum length of the name. */
    public static final int NAME_MAX_LENGTH = 100;
    /** Maximum length of the description of an operative. */
    public static final int TEXT_MAX_LENGTH = 5000;

    /**
     * @param report the report to check.
     * @return the violations found as translatable codes; empty if the report is valid.
     */
    public List<Violation> violationsOf(final Report report) {
        List<Violation> result = new ArrayList<>();
        String name = report.getName();
        if (name == null || name.isBlank()) {
            result.add(Violation.of("name", Violation.REQUIRED));
        } else if (name.length() > NAME_MAX_LENGTH) {
            result.add(Violation.of("name", Violation.LENGTH, 1, NAME_MAX_LENGTH));
        }
        if (report.getFaction() == null || report.getFaction().isBlank()) {
            result.add(Violation.of("faction", Violation.REQUIRED));
        }
        if (report.getDate() == null) {
            result.add(Violation.of("date", Violation.REQUIRED));
        }
        if (report.getSuccess() == null) {
            result.add(Violation.of("success", Violation.REQUIRED));
        }
        for (OperativeReportDebrief member : report.getTeam()) {
            String description = member.getDescription();
            if (description != null && description.length() > TEXT_MAX_LENGTH) {
                result.add(Violation.of("team[" + member.getOperative() + "].description", Violation.LENGTH, 1,
                        TEXT_MAX_LENGTH));
            }
        }
        result.addAll(ImageUrlPolicy.violationsOf("imageUrl", report.getImageUrl(), Violation.IMAGE_URL));
        return List.copyOf(result);
    }
}
