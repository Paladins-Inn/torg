/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Matches language ranges against the supported locales (ADR-044). Shared by the locale resolution of a request and
 * the localisation with an explicit locale; it needs no servlet API.
 */
final class LocaleMatcher {
    private LocaleMatcher() {
    }

    /**
     * @param languageRanges a language tag or an {@code Accept-Language} header value, may be {@code null}
     * @param supported      the supported locales in order of preference
     * @return the supported locale that best matches, honouring the order of preference (any {@code en-*} range
     *         matches {@code en-GB}); empty if there is none or the value is malformed
     */
    static Optional<Locale> match(String languageRanges, List<Locale> supported) {
        if (languageRanges == null || languageRanges.isBlank()) {
            return Optional.empty();
        }
        List<Locale.LanguageRange> ranges;
        try {
            ranges = Locale.LanguageRange.parse(languageRanges);
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
        // In order of the user's preference: the first range that any supported locale satisfies wins.
        for (var range : ranges) {
            if (range.getWeight() <= 0 || "*".equals(range.getRange())) {
                continue;
            }
            var single = List.of(range);
            var exact = Locale.lookup(single, supported);
            if (exact != null) {
                return Optional.of(exact);
            }
            // en-US is satisfied by en-GB: fall back to any supported variant of the same language
            var language = new Locale.LanguageRange(range.getRange().split("-")[0]);
            var broader = Locale.filter(List.of(language), supported);
            if (!broader.isEmpty()) {
                return Optional.of(broader.getFirst());
            }
        }
        return Optional.empty();
    }
}
