/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * The rule of the slug of a faction (ADR-043): a lower-case letter followed by 1 to 62 lower-case letters, digits, or
 * hyphens, never the shape of a UUID, and never a reserved slug.
 *
 * <p>The API addresses a faction by its UUID or by its slug on the same path. The first negative lookahead keeps a
 * UUID that begins with {@code a} to {@code f} from matching the slug rule, so the controller methods for the UUID and
 * for the slug never match the same value. The second negative lookahead excludes the reserved slugs: the UI uses them
 * as action paths, such as {@code /factions/new}, so a faction with such a slug would have a detail page that nobody
 * can reach. The controller mappings, the validation at creation, and the database {@code CHECK} constraint use this
 * rule.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class FactionSlug {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private FactionSlug() {
    }

    /** The strict UUID shape 8-4-4-4-12 of lower-case hexadecimal digits. */
    public static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    /**
     * The reserved slugs as alternatives of a regular expression, separated by {@code |}. A further reserved slug is
     * added here; {@link #RESERVED} and {@link #PATTERN} follow.
     */
    private static final String RESERVED_ALTERNATIVES = "new";
    /** The reserved slugs, which the UI uses as action paths: no faction may have one of them. */
    public static final Set<String> RESERVED = Set.of(RESERVED_ALTERNATIVES.split("\\|"));
    /**
     * The slug rule: no UUID shape, no reserved slug, a lower-case letter first, 2 to 63 characters of a-z, 0-9, and
     * the hyphen.
     */
    public static final String PATTERN = "(?!" + UUID_PATTERN + "$)(?!(?:" + RESERVED_ALTERNATIVES + ")$)"
            + "[a-z][a-z0-9-]{1,62}";
    /** The longest slug. */
    public static final int MAX_LENGTH = 63;

    private static final Pattern SLUG = Pattern.compile(PATTERN);

    /**
     * @param slug the value to check, may be {@code null}.
     * @return {@code true} if the value is a slug of a faction; a reserved slug is none.
     */
    public static boolean isValid(final String slug) {
        return slug != null && SLUG.matcher(slug).matches();
    }

    /**
     * @param slug the value to check, may be {@code null}.
     * @return {@code true} if the value is a reserved slug.
     */
    public static boolean isReserved(final String slug) {
        return slug != null && RESERVED.contains(slug);
    }
}
