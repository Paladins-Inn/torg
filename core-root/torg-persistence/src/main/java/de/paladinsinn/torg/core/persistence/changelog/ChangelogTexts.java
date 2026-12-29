/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.changelog;

import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Function;

/** The UI texts of the fragment {@code torg/database/changelog.jte} in the bundles {@value #BUNDLE} (ADR-044). */
public final class ChangelogTexts {
    /** The base name of the bundles. */
    public static final String BUNDLE = "i18n/torg-database-changelog";

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private ChangelogTexts() {
    }

    /**
     * @param locale the language of the texts; an unknown language selects English
     * @return a function from key to text
     */
    public static Function<String, String> forLocale(final Locale locale) {
        return ResourceBundle.getBundle(BUNDLE, locale,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES))::getString;
    }
}
