/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.i18n;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResourceBundleCompletenessTest {
    private static final Locale ES_ES = Locale.forLanguageTag("es-ES");

    @Test
    void consistentBundlesHaveNoProblems() {
        assertThat(ResourceBundleCompleteness.problems("i18n-fixture/ok",
                List.of(Locale.UK, Locale.GERMAN), List.of(Locale.FRENCH, ES_ES))).isEmpty();
    }

    @Test
    void reportsMissingKeysUnknownKeysAndPlaceholderMismatches() {
        var problems = ResourceBundleCompleteness.problems("i18n-fixture/bad",
                List.of(Locale.GERMAN), List.of(Locale.FRENCH));

        assertThat(problems).containsExactly(
                "i18n-fixture/bad [de]: missing key farewell",
                "i18n-fixture/bad [de]: placeholders of greeting differ from the base bundle [0] vs []",
                "i18n-fixture/bad [fr]: unknown key extra",
                "i18n-fixture/bad [fr]: placeholders of greeting differ from the base bundle [0] vs [0, 1]");
    }

    @Test
    void reportsAMissingCompleteBundleButAcceptsMissingOptionalOnes() {
        assertThat(ResourceBundleCompleteness.problems("i18n-fixture/ok",
                List.of(Locale.ITALIAN), List.of(Locale.JAPANESE)))
                .containsExactly("i18n-fixture/ok [it]: bundle not found");
    }

    @Test
    void reportsAMissingBaseBundle() {
        assertThat(ResourceBundleCompleteness.problems("i18n-fixture/nothing", List.of(Locale.GERMAN), List.of()))
                .containsExactly("i18n-fixture/nothing.properties: base bundle not found");
    }

    @Test
    void unreadableBundlesAreReportedAsErrors() {
        var original = Thread.currentThread().getContextClassLoader();
        Thread.currentThread().setContextClassLoader(new ClassLoader(original) {
            @Override
            public InputStream getResourceAsStream(String name) {
                return new InputStream() {
                    @Override
                    public int read() throws IOException {
                        throw new IOException("boom");
                    }
                };
            }
        });
        try {
            assertThatThrownBy(() -> ResourceBundleCompleteness.problems("x", List.of(), List.of()))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("x.properties");
        } finally {
            Thread.currentThread().setContextClassLoader(original);
        }
    }

    @Test
    void utilityClassCanBeInstantiatedReflectivelyOnlyForCoverage() throws Exception {
        var constructor = ResourceBundleCompleteness.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertThat(constructor.newInstance()).isNotNull();
    }
}
