/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import java.util.regex.Pattern;

/**
 * The rule of the slug of a {@link Faction}, the same as in the DCIS (ADR-043): a lower-case letter followed by 1 to 62
 * lower-case letters, digits, or hyphens, never the shape of a UUID, and never the reserved slug {@code new}. The
 * {@code CHECK} constraint of the table {@code torg_faction} holds the same rule. The systems share no code besides the
 * core modules, so the rule stands in both.
 */
public final class FactionSlug {
    /** The slug rule as a regular expression for the whole value. */
    public static final String PATTERN = "(?![0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$)(?!new$)"
            + "[a-z][a-z0-9-]{1,62}";

    private static final Pattern SLUG = Pattern.compile(PATTERN);

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private FactionSlug() {
    }

    /**
     * Checks a value against the rule.
     *
     * @param slug the value, may be {@code null}
     * @return {@code true} if the value is a slug of a faction
     */
    public static boolean isValid(final String slug) {
        return slug != null && SLUG.matcher(slug).matches();
    }
}
