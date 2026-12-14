/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import java.util.Arrays;
import java.util.stream.Collectors;

/** Fallback display names for slugs that have no translation, so a new slug never breaks the UI. */
public final class SlugLabels {
    private SlugLabels() {
    }

    /**
     * @param slug a slug such as {@code core-earth}, may be {@code null}
     * @return the humanized form {@code Core Earth}; empty for {@code null} or blank slugs
     */
    public static String humanize(String slug) {
        if (slug == null || slug.isBlank()) {
            return "";
        }
        return Arrays.stream(slug.split("[-_\\s]+"))
                .filter(word -> !word.isEmpty())
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" "));
    }
}
