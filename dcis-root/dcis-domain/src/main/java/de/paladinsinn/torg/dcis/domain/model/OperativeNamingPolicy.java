/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * DCIS rule for the name of an operative.
 *
 * <p>Both must be 3 to 100 characters long and match {@value #NAME_PATTERN} (carried over unchanged from the
 * former bean validation constraints of the persistence entity; validated in the use case per constitution §I).</p>
 *
 * <p>Names that start with {@value Operative#PSEUDONYM_PREFIX}, in any case of the letters, are reserved for deleted
 * operatives (ADR-041): nobody gives such a name to an operative, so nobody imitates a pseudonym or the state that the
 * DCIS recognises by it.</p>
 *
 * @author klenkes74
 * @since 1.0.0
 */
public class OperativeNamingPolicy {
    /** The pattern the name has to match. */
    public static final String NAME_PATTERN = "^[a-zA-Z][-a-zA-Z0-9]{1,61}(.[a-zA-Z][-a-zA-Z0-9]{1,61}){0,4}$";
    /** Minimum length of the name. */
    public static final int MIN_LENGTH = 3;
    /** Maximum length of the name. */
    public static final int MAX_LENGTH = 100;

    private static final Pattern PATTERN = Pattern.compile(NAME_PATTERN);

    /**
     * @param operative the operative to check.
     * @return the violations found as English messages; empty if the operative is valid.
     */
    public List<String> violations(final Operative operative) {
        return violationsOf(operative).stream().map(Violation::message).toList();
    }

    /**
     * @param operative the operative to check.
     * @return the violations found as translatable codes; empty if the operative is valid.
     */
    public List<Violation> violationsOf(final Operative operative) {
        List<Violation> result = new ArrayList<>();
        check("name", operative.getName(), result);
        return List.copyOf(result);
    }

    /**
     * @param name     the new name of the operative; {@code null} for none.
     * @param previous the stored name; {@code null} for a new operative. A reactivated operative keeps its pseudonym
     *                 until its owner changes it, so an unchanged name is no violation.
     * @return the violation if the change gives the operative a name that is reserved for pseudonyms; empty otherwise.
     */
    public Optional<Violation> reservedNameViolation(final String name, final String previous) {
        return name != null && !name.equals(previous)
                && name.toLowerCase(Locale.ROOT).startsWith(Operative.PSEUDONYM_PREFIX)
                ? Optional.of(Violation.of("name", Violation.RESERVED, Operative.PSEUDONYM_PREFIX))
                : Optional.empty();
    }

    private static void check(final String field, final String value, final List<Violation> result) {
        if (value == null) {
            result.add(Violation.of(field, Violation.REQUIRED));
            return;
        }
        if (value.length() < MIN_LENGTH || value.length() > MAX_LENGTH) {
            result.add(Violation.of(field, Violation.LENGTH, MIN_LENGTH, MAX_LENGTH));
        }
        if (!PATTERN.matcher(value).matches()) {
            result.add(Violation.of(field, Violation.PATTERN, NAME_PATTERN));
        }
    }
}
