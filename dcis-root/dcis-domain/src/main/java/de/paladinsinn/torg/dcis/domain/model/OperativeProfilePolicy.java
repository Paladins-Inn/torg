/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * DCIS rule for the profile of an operative: faction, cosm, occupation and portrait.
 *
 * <p>Faction and cosm are slugs ({@value #SLUG_PATTERN}, at most {@value #SLUG_MAX_LENGTH} characters), the
 * occupation has at most {@value #OCCUPATION_MAX_LENGTH} characters and the portrait is either an uploaded image
 * ({@code /images/<uuid>}) or an {@code https://} URL of at most {@value #PORTRAIT_MAX_LENGTH} characters.</p>
 *
 * @author klenkes74
 * @since 1.0.0
 */
public class OperativeProfilePolicy {
    /** The pattern of slugs; possessive quantifiers keep the match free of recursion for long input. */
    public static final String SLUG_PATTERN = "^[a-z0-9]++(?:-[a-z0-9]++)*+$";
    /** Maximum length of slugs. */
    public static final int SLUG_MAX_LENGTH = 128;
    /** Maximum length of the occupation. */
    public static final int OCCUPATION_MAX_LENGTH = 100;
    /** Maximum length of the portrait url. */
    public static final int PORTRAIT_MAX_LENGTH = ImageUrlPolicy.MAX_LENGTH;

    private static final Pattern SLUG = Pattern.compile(SLUG_PATTERN);

    /**
     * @param operative the operative to check.
     * @return the violations found; empty if the profile is valid.
     */
    public List<Violation> violationsOf(final Operative operative) {
        List<Violation> result = new ArrayList<>();
        checkSlug("faction", operative.getFaction(), result);
        checkSlug("cosm", operative.getCosm(), result);

        String occupation = operative.getOccupation();
        if (occupation != null && occupation.length() > OCCUPATION_MAX_LENGTH) {
            result.add(Violation.of("occupation", Violation.LENGTH, 0, OCCUPATION_MAX_LENGTH));
        }

        checkPortrait(operative.getPortraitUrl(), result);
        return List.copyOf(result);
    }

    private static void checkSlug(final String field, final String value, final List<Violation> result) {
        if (value == null || value.isEmpty()) {
            result.add(Violation.of(field, Violation.REQUIRED));
            return;
        }
        if (value.length() > SLUG_MAX_LENGTH) {
            result.add(Violation.of(field, Violation.LENGTH, 1, SLUG_MAX_LENGTH));
        }
        if (!SLUG.matcher(value).matches()) {
            result.add(Violation.of(field, Violation.SLUG));
        }
    }

    /** The portrait follows the rule of every image url of the DCIS ({@link ImageUrlPolicy}). */
    private static void checkPortrait(final String url, final List<Violation> result) {
        result.addAll(ImageUrlPolicy.violationsOf("portraitUrl", url, Violation.PORTRAIT_URL));
    }
}
