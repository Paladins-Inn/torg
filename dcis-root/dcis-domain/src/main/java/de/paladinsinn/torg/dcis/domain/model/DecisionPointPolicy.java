/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * DCIS rule for the data and the rating of a decision point (ADR-062).
 *
 * <p>The name has 1 to {@value #NAME_MAX_LENGTH} characters, the short description 1 to
 * {@value #SHORT_DESCRIPTION_MAX_LENGTH}, and the optional long text at most {@value #LONG_TEXT_MAX_LENGTH}. Earliest
 * start and target time are mandatory, and the target time lies after the earliest start (code
 * {@link Violation#TIME_ORDER}). A decision point has at least one faction, and every faction is a faction slug
 * ({@link FactionSlug}); whether the factions exist is checked by the use case. At creation, the target time lies in
 * the future ({@link Violation#NOT_IN_FUTURE}); after the first rating, the factions no longer change
 * ({@link Violation#DECISION_POINT_RATED}). A rating needs the state {@code due} for the first rating
 * ({@link Violation#DECISION_POINT_NOT_DUE}), the long text, and a whole number of XP from {@code 0} to
 * {@value #MAX_XP} for every faction of the point and for no other faction
 * ({@link Violation#FACTION_NOT_IN_DECISION_POINT}). Validated in the use case per constitution section I.</p>
 *
 * @author klenkes74
 * @since 2.1.1
 */
public class DecisionPointPolicy {
    /** Maximum length of the name. */
    public static final int NAME_MAX_LENGTH = 100;
    /** Maximum length of the short description. */
    public static final int SHORT_DESCRIPTION_MAX_LENGTH = 500;
    /** Maximum length of the long text, the world history. */
    public static final int LONG_TEXT_MAX_LENGTH = 20_000;
    /** The most XP that a rating gives to one faction. */
    public static final int MAX_XP = 100_000;
    /** The prefix of the field of the XP of one faction in a rating, followed by the faction slug. */
    public static final String XP_FIELD = "xp.";

    /**
     * The rules of every saved decision point.
     *
     * @param point the decision point to check.
     * @return the violations found as translatable codes; empty if the decision point is valid.
     */
    public List<Violation> violationsOf(final DecisionPoint point) {
        List<Violation> result = new ArrayList<>();
        text(result, "name", point.getName(), true, NAME_MAX_LENGTH);
        text(result, "shortDescription", point.getShortDescription(), true, SHORT_DESCRIPTION_MAX_LENGTH);
        text(result, "longText", point.getLongText(), false, LONG_TEXT_MAX_LENGTH);
        OffsetDateTime start = point.getEarliestStart();
        OffsetDateTime target = point.getTarget();
        if (start == null) {
            result.add(Violation.of("earliestStart", Violation.REQUIRED));
        }
        if (target == null) {
            result.add(Violation.of("target", Violation.REQUIRED));
        } else if (start != null && !target.isAfter(start)) {
            result.add(Violation.of("target", Violation.TIME_ORDER, "earliestStart"));
        }
        if (point.getFactions().isEmpty()) {
            result.add(Violation.of("factions", Violation.REQUIRED));
        }
        point.getFactions().stream()
                .filter(faction -> !FactionSlug.isValid(faction))
                .forEach(faction -> result.add(Violation.of("factions", Violation.PATTERN, FactionSlug.PATTERN)));
        return List.copyOf(result);
    }

    /**
     * The rules of a new decision point: the rules of every decision point, and a target time in the future.
     *
     * @param point the new decision point.
     * @param clock the clock to read the current time from.
     * @return the violations found; empty if the decision point is valid.
     */
    public List<Violation> violationsOfNew(final DecisionPoint point, final Clock clock) {
        List<Violation> result = new ArrayList<>(violationsOf(point));
        if (point.getTarget() != null && !point.getTarget().isAfter(OffsetDateTime.now(clock))) {
            result.add(Violation.of("target", Violation.NOT_IN_FUTURE));
        }
        return List.copyOf(result);
    }

    /**
     * The rules of a change: the rules of every decision point, and the factions of a rated decision point stay.
     *
     * @param stored  the stored decision point.
     * @param changed the changed decision point.
     * @return the violations found; empty if the change is valid.
     */
    public List<Violation> violationsOfChange(final DecisionPoint stored, final DecisionPoint changed) {
        List<Violation> result = new ArrayList<>(violationsOf(changed));
        if (stored.isRated() && !stored.getFactions().equals(changed.getFactions())) {
            result.add(Violation.of("factions", Violation.DECISION_POINT_RATED));
        }
        return List.copyOf(result);
    }

    /**
     * The rules of a rating.
     *
     * @param point the decision point to rate.
     * @param xp    the XP per faction slug; a missing or {@code null} value counts as missing.
     * @param clock the clock to read the current time from.
     * @return the violations found; empty if the rating is valid.
     */
    public List<Violation> violationsOfRating(final DecisionPoint point, final Map<String, Integer> xp,
                                              final Clock clock) {
        List<Violation> result = new ArrayList<>();
        if (!point.isRated() && !point.hasReachedTarget(clock)) {
            result.add(Violation.of("target", Violation.DECISION_POINT_NOT_DUE));
        }
        if (point.getLongText() == null || point.getLongText().isBlank()) {
            result.add(Violation.of("longText", Violation.REQUIRED));
        }
        point.getFactions().stream().sorted().forEach(faction -> {
            Integer value = xp.get(faction);
            if (value == null) {
                result.add(Violation.of(XP_FIELD + faction, Violation.REQUIRED));
            } else if (value < 0 || value > MAX_XP) {
                result.add(Violation.of(XP_FIELD + faction, Violation.RANGE, 0, MAX_XP));
            }
        });
        xp.keySet().stream()
                .filter(Objects::nonNull)
                .filter(faction -> !point.isAssignedTo(faction))
                .sorted()
                .forEach(faction -> result.add(Violation.of("xp", Violation.FACTION_NOT_IN_DECISION_POINT, faction)));
        return List.copyOf(result);
    }

    private static void text(final List<Violation> result, final String field, final String value,
                             final boolean required, final int maxLength) {
        if (value == null || value.isBlank()) {
            if (required) {
                result.add(Violation.of(field, Violation.REQUIRED));
            }
        } else if (value.length() > maxLength) {
            result.add(Violation.of(field, Violation.LENGTH, required ? 1 : 0, maxLength));
        }
    }
}
