/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * DCIS rule for the namespace and name of an operative.
 *
 * <p>Both must be 3 to 100 characters long and match {@value #NAME_PATTERN} (carried over unchanged from the
 * former bean validation constraints of the persistence entity; validated in the use case per constitution §I).</p>
 *
 * @author klenkes74
 * @since 1.0.0
 */
public final class OperativeNamingPolicy {
    /** The pattern namespace and name have to match. */
    public static final String NAME_PATTERN = "^[a-zA-Z][-a-zA-Z0-9]{1,61}(.[a-zA-Z][-a-zA-Z0-9]{1,61}){0,4}$";
    /** Minimum length of namespace and name. */
    public static final int MIN_LENGTH = 3;
    /** Maximum length of namespace and name. */
    public static final int MAX_LENGTH = 100;

    private static final Pattern PATTERN = Pattern.compile(NAME_PATTERN);

    /**
     * @param operative the operative to check.
     * @return the violations found; empty if the operative is valid.
     */
    public List<String> violations(final Operative operative) {
        List<String> result = new ArrayList<>();
        check("nameSpace", operative.getNameSpace(), result);
        check("name", operative.getName(), result);
        return List.copyOf(result);
    }

    private static void check(final String field, final String value, final List<String> result) {
        if (value == null) {
            result.add(field + " must not be null.");
            return;
        }
        if (value.length() < MIN_LENGTH || value.length() > MAX_LENGTH) {
            result.add(field + ": The length of the string must be between " + MIN_LENGTH + " and "
                    + MAX_LENGTH + " characters long.");
        }
        if (!PATTERN.matcher(value).matches()) {
            result.add(field + ": The string must match the pattern '" + NAME_PATTERN + "'");
        }
    }
}
