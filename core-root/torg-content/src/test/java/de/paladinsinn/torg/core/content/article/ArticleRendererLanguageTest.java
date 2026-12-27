/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the language changes inside an article (WCAG 3.1.2): the sanitiser keeps a valid BCP 47 {@code lang} on
 * {@code span}, {@code div}, {@code p}, {@code blockquote}, and {@code q}, and drops an invalid value and {@code lang}
 * on every other element.
 */
class ArticleRendererLanguageTest {
    private final ArticleRenderer renderer = new ArticleRenderer();

    @ParameterizedTest
    @ValueSource(strings = {"span", "div", "p", "blockquote", "q"})
    void aValidLanguageSurvivesOnAnAllowedElement(final String element) {
        String html = renderer.render("Text <" + element + " lang=\"de-DE\">Danke</" + element + "> more");

        assertThat(html).contains("<" + element + " lang=\"de-DE\">Danke</" + element + ">");
    }

    @ParameterizedTest
    @ValueSource(strings = {"de\" onclick=", "x1234567890", "d", "de-", "de_DE", "de-toolongsubtag"})
    void anInvalidLanguageIsDropped(final String value) {
        String html = renderer.render("Text <span lang='" + value + "'>Danke</span> more");

        assertThat(html).contains("Danke").doesNotContain("lang=", "onclick");
    }

    @ParameterizedTest
    @ValueSource(strings = {"strong", "em", "h2", "li", "td", "a"})
    void aLanguageOnAnElementThatIsNotAllowedIsDropped(final String element) {
        String html = renderer.render("Text <" + element + " lang=\"de\">Danke</" + element + "> more");

        assertThat(html).contains("Danke").doesNotContain("lang=");
    }
}
