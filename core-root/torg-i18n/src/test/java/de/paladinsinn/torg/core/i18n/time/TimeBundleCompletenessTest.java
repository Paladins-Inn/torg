/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** The time texts of torg-i18n are complete in all four languages (ADR-044). */
class TimeBundleCompletenessTest {
    @Test
    void everyLanguageCarriesEveryKey() {
        assertThat(ResourceBundleCompleteness.problems(TimeFormats.BUNDLE,
                List.of(Locale.GERMAN, Locale.FRENCH, Locale.forLanguageTag("es")), List.of())).isEmpty();
    }

    @Test
    void everyErrorCodeHasAText() throws Exception {
        for (var field : TimeInputError.class.getFields()) {
            if (field.getType() == String.class) {
                var code = (String) field.get(null);
                for (var locale : List.of(Locale.UK, Locale.GERMAN, Locale.FRENCH, Locale.forLanguageTag("es"))) {
                    assertThat(TimeFormats.message(new TimeInputError(TimeInputPart.DATE, code), locale))
                            .as("%s [%s]", code, locale).isNotEqualTo(code);
                }
            }
        }
    }
}
