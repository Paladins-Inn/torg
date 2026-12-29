/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The footer (ADR-065) links the page with the state of the system only if one is configured. The link opens a new tab
 * and says so in the language of the page.
 */
class FooterTest {
    private static String footer(final String language, final String statusUrl) {
        CenFrame frame = new CenFrame(WebTestTexts.texts().forLocale(Locale.forLanguageTag(language)), "", "SYN",
                "delphi-council", List.of(), List.of(), null, null, statusUrl);
        StringOutput output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render("cen/layout/footer.jte", frame, output);
        return output.toString();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"en|System Status|(opens in a new tab)",
        "de|Systemstatus|(öffnet in einem neuen Tab)", "fr|État du système|(s'ouvre dans un nouvel onglet)",
        "es|Estado del sistema|(se abre en una pestaña nueva)"}, quoteCharacter = '"')
    void theFooterLinksTheStateOfTheSystemInANewTab(final String language, final String label, final String note) {
        assertThat(footer(language, "https://status.example.org/cen")).contains(
                "<a href=\"https://status.example.org/cen\" target=\"_blank\" rel=\"noopener noreferrer\">" + label
                        + "<span class=\"visually-hidden\"> " + note + "</span></a>");
    }

    /** Every application has the same order (ADR-054). */
    @Test
    void theLinksOfTheFooterHaveTheSharedOrder() {
        assertThat(footer("en", "https://status.example.org/cen")).containsSubsequence(
                "/articles/imprint", "/articles/terms-of-service", "/articles/data-protection", "ookie",
                "/articles/about", "/articles/changelog", "https://status.example.org/cen");
    }

    @Test
    void withoutAConfiguredPageTheFooterHasNoSuchLink() {
        assertThat(footer("en", null)).contains("Changelog").doesNotContain("System Status", "target=");
    }
}
