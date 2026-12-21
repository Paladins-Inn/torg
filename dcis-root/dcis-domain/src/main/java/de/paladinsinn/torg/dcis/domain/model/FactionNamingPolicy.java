/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;

/**
 * DCIS rule for the slug, the name, and the description of a faction.
 *
 * <p>The slug follows {@link FactionSlug#PATTERN} and is no reserved slug ({@link FactionSlug#RESERVED}, reported with
 * the code {@link Violation#RESERVED}), the name has 1 to {@value #NAME_MAX_LENGTH} characters, and the
 * optional description has at most {@value #DESCRIPTION_MAX_LENGTH} characters. Validated in the use case per
 * constitution §I.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class FactionNamingPolicy {
    /** Minimum length of the name. */
    public static final int NAME_MIN_LENGTH = 1;
    /** Maximum length of the name. */
    public static final int NAME_MAX_LENGTH = 100;
    /** Maximum length of the description. */
    public static final int DESCRIPTION_MAX_LENGTH = 5000;

    /**
     * @param faction the faction to check.
     * @return the violations found as translatable codes; empty if the faction is valid.
     */
    public List<Violation> violationsOf(final Faction faction) {
        List<Violation> result = new ArrayList<>();

        String slug = faction.getSlug();
        if (slug == null) {
            result.add(Violation.of("slug", Violation.REQUIRED));
        } else if (FactionSlug.isReserved(slug)) {
            result.add(Violation.of("slug", Violation.RESERVED, slug));
        } else if (!FactionSlug.isValid(slug)) {
            result.add(Violation.of("slug", Violation.PATTERN, FactionSlug.PATTERN));
        }

        String name = faction.getName();
        if (name == null || name.isBlank()) {
            result.add(Violation.of("name", Violation.REQUIRED));
        } else if (name.length() > NAME_MAX_LENGTH) {
            result.add(Violation.of("name", Violation.LENGTH, NAME_MIN_LENGTH, NAME_MAX_LENGTH));
        }

        String description = faction.getDescription();
        if (description != null && description.length() > DESCRIPTION_MAX_LENGTH) {
            result.add(Violation.of("description", Violation.LENGTH, 0, DESCRIPTION_MAX_LENGTH));
        }
        return List.copyOf(result);
    }
}
