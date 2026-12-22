/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.time.Period;
import java.util.ArrayList;
import java.util.List;

/**
 * DCIS rule for the data of a mission.
 *
 * <p>The name has 1 to {@value #NAME_MAX_LENGTH} characters. Description and the three success criteria are mandatory
 * and have at most {@value #TEXT_MAX_LENGTH} characters. The start is mandatory, the period is a positive ISO 8601
 * period (code {@link Violation#PERIOD}), the optional DriveThruRPG URL is an {@code https://} URL of at most
 * {@value #URL_MAX_LENGTH} characters (code {@link Violation#URL}), the mission has at least one faction, and every
 * faction is a faction slug ({@link FactionSlug}). The optional title image follows {@link ImageUrlPolicy} (code
 * {@link Violation#IMAGE_URL}). Whether the factions exist is checked by the use case. Validated in the use case per
 * constitution §I.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class MissionPolicy {
    /** Minimum length of the name. */
    public static final int NAME_MIN_LENGTH = 1;
    /** Maximum length of the name. */
    public static final int NAME_MAX_LENGTH = 100;
    /** Maximum length of the description and of the success criteria. */
    public static final int TEXT_MAX_LENGTH = 5000;
    /** Maximum length of the DriveThruRPG URL. */
    public static final int URL_MAX_LENGTH = 500;
    /** The prefix of the DriveThruRPG URL. */
    public static final String URL_PREFIX = "https://";

    /**
     * @param mission the mission to check.
     * @return the violations found as translatable codes; empty if the mission is valid.
     */
    public List<Violation> violationsOf(final Mission mission) {
        List<Violation> result = new ArrayList<>();

        String name = mission.getName();
        if (name == null || name.isBlank()) {
            result.add(Violation.of("name", Violation.REQUIRED));
        } else if (name.length() > NAME_MAX_LENGTH) {
            result.add(Violation.of("name", Violation.LENGTH, NAME_MIN_LENGTH, NAME_MAX_LENGTH));
        }

        text(result, "description", mission.getDescription());
        text(result, "successCriteria", mission.getSuccessCriteria());
        text(result, "goodSuccessCriteria", mission.getGoodSuccessCriteria());
        text(result, "outstandingSuccessCriteria", mission.getOutstandingSuccessCriteria());

        if (mission.getStart() == null) {
            result.add(Violation.of("start", Violation.REQUIRED));
        }

        Period period = mission.getPeriod();
        if (period == null) {
            result.add(Violation.of("period", Violation.REQUIRED));
        } else if (period.isZero() || period.isNegative()) {
            result.add(Violation.of("period", Violation.PERIOD));
        }

        String url = mission.getDriveThruUrl();
        if (url != null && (!url.startsWith(URL_PREFIX) || url.length() <= URL_PREFIX.length()
                || url.length() > URL_MAX_LENGTH || url.chars().anyMatch(Character::isWhitespace))) {
            result.add(Violation.of("driveThruUrl", Violation.URL));
        }

        if (mission.getFactions().isEmpty()) {
            result.add(Violation.of("factions", Violation.REQUIRED));
        }
        mission.getFactions().stream()
                .filter(faction -> !FactionSlug.isValid(faction))
                .forEach(faction -> result.add(Violation.of("factions", Violation.PATTERN, FactionSlug.PATTERN)));
        result.addAll(ImageUrlPolicy.violationsOf("imageUrl", mission.getImageUrl(), Violation.IMAGE_URL));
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
