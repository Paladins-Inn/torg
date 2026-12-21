/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.List;

/**
 * A violated DCIS rule: the field, a stable code (translated by the adapters) and the arguments of the message.
 *
 * <p>Codes: {@code violation.required}, {@code violation.length} (args min, max), {@code violation.pattern}
 * (args pattern), {@code violation.reserved} (args the reserved value), {@code violation.slug},
 * {@code violation.portrait-url}, {@code violation.unknown-faction}, {@code violation.unknown-cosm}.</p>
 *
 * @param field the name of the field violating the rule.
 * @param code  the stable violation code.
 * @param args  the arguments of the message.
 * @author klenkes74
 * @since 1.0.0
 */
public record Violation(String field, String code, List<Object> args) {
    /** The value is missing. */
    public static final String REQUIRED = "violation.required";
    /** The length is out of range (args min, max). */
    public static final String LENGTH = "violation.length";
    /** The value does not match a pattern (args pattern). */
    public static final String PATTERN = "violation.pattern";
    /** The value is a reserved word, such as the slug {@code new} (args the reserved value). */
    public static final String RESERVED = "violation.reserved";
    /** The value is no slug. */
    public static final String SLUG = "violation.slug";
    /** The value is no valid portrait url. */
    public static final String PORTRAIT_URL = "violation.portrait-url";
    /** The faction is not known. */
    public static final String UNKNOWN_FACTION = "violation.unknown-faction";
    /** The cosm is not known. */
    public static final String UNKNOWN_COSM = "violation.unknown-cosm";

    /**
     * Normalizes the arguments.
     *
     * @param field the name of the field violating the rule.
     * @param code  the stable violation code.
     * @param args  the arguments of the message.
     */
    public Violation {
        args = args == null ? List.of() : List.copyOf(args);
    }

    /**
     * @param field the field.
     * @param code  the code.
     * @param args  the message arguments.
     * @return the violation.
     */
    public static Violation of(final String field, final String code, final Object... args) {
        return new Violation(field, code, List.of(args));
    }

    /**
     * @return the English message of the violation.
     */
    public String message() {
        return switch (code) {
            case REQUIRED -> field + " must not be null.";
            case LENGTH -> field + ": The length of the string must be between " + args.get(0) + " and "
                    + args.get(1) + " characters long.";
            case PATTERN -> field + ": The string must match the pattern '" + args.get(0) + "'";
            case RESERVED -> field + ": The string must not be the reserved word '" + args.get(0) + "'.";
            case SLUG -> field + ": The string must be a slug of lowercase letters, digits and single hyphens.";
            case PORTRAIT_URL -> field + ": The portrait must be an uploaded image (/images/<uuid>) or an https URL.";
            case UNKNOWN_FACTION -> field + ": The faction is not known.";
            case UNKNOWN_COSM -> field + ": The cosm is not known.";
            default -> field + ": " + code;
        };
    }
}
