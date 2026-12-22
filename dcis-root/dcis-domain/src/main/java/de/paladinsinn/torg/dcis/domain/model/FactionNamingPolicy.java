/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * DCIS rule for the slug, the name, the cosm, the system name, and the description of a faction.
 *
 * <p>The slug follows {@link FactionSlug#PATTERN} and is no reserved slug ({@link FactionSlug#RESERVED}, reported with
 * the code {@link Violation#RESERVED}), and the name has 1 to {@value #NAME_MAX_LENGTH} characters. The cosm is a
 * mandatory slug of at most {@value FactionSlug#MAX_LENGTH} characters. The optional system name has at most
 * {@value #SYSTEM_NAME_MAX_LENGTH} characters, and the optional description has at most
 * {@value #DESCRIPTION_MAX_LENGTH} characters. Validated in the use case per constitution §I.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
public final class FactionNamingPolicy {
    /** Minimum length of the name. */
    public static final int NAME_MIN_LENGTH = 1;
    /** Maximum length of the name. */
    public static final int NAME_MAX_LENGTH = 100;
    private static final Pattern COSM_SLUG = Pattern.compile(OperativeProfilePolicy.SLUG_PATTERN);
    /** Maximum length of the system name. */
    public static final int SYSTEM_NAME_MAX_LENGTH = 100;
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

        String systemName = faction.getSystemName();
        if (systemName != null && systemName.length() > SYSTEM_NAME_MAX_LENGTH) {
            result.add(Violation.of("systemName", Violation.LENGTH, 0, SYSTEM_NAME_MAX_LENGTH));
        }

        String cosm = faction.getCosm();
        if (cosm == null || cosm.isBlank()) {
            result.add(Violation.of("cosm", Violation.REQUIRED));
        } else if (cosm.length() > FactionSlug.MAX_LENGTH) {
            result.add(Violation.of("cosm", Violation.LENGTH, 1, FactionSlug.MAX_LENGTH));
        } else if (!COSM_SLUG.matcher(cosm).matches()) {
            result.add(Violation.of("cosm", Violation.SLUG));
        }

        String description = faction.getDescription();
        if (description != null && description.length() > DESCRIPTION_MAX_LENGTH) {
            result.add(Violation.of("description", Violation.LENGTH, 0, DESCRIPTION_MAX_LENGTH));
        }
        return List.copyOf(result);
    }
}
