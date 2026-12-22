/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class LocaleMatcherTest {
    private static final List<Locale> SUPPORTED = List.of(
            Locale.forLanguageTag("en-GB"), Locale.GERMAN, Locale.FRENCH, Locale.forLanguageTag("es-ES"));

    @Test
    void matchesExactlyOrByLanguage() {
        assertThat(LocaleMatcher.match("de", SUPPORTED)).contains(Locale.GERMAN);
        assertThat(LocaleMatcher.match("en-US", SUPPORTED)).contains(Locale.forLanguageTag("en-GB"));
        assertThat(LocaleMatcher.match("ja;q=0.9, fr;q=0.5", SUPPORTED)).contains(Locale.FRENCH);
    }

    @Test
    void findsNothingForEmptyMalformedOrUnsupportedRanges() {
        assertThat(LocaleMatcher.match(null, SUPPORTED)).isEmpty();
        assertThat(LocaleMatcher.match(" ", SUPPORTED)).isEmpty();
        assertThat(LocaleMatcher.match("not a range;;", SUPPORTED)).isEmpty();
        assertThat(LocaleMatcher.match("ja, *, de;q=0", SUPPORTED)).isEmpty();
    }
}
