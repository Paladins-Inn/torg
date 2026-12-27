/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the language changes inside catalog markup (WCAG 3.1.2): the sanitizer of the pipeline keeps a valid BCP 47
 * {@code lang} on {@code span}, {@code div}, {@code p}, {@code blockquote}, and {@code q}, and drops an invalid value
 * and {@code lang} on every other element.
 */
class MarkupLanguageAttributeTest {
    private final ConditionalBlockProcessor conditionalProcessor = new ConditionalBlockProcessor();
    private final EntityReferenceProcessor entityProcessor = new EntityReferenceProcessor();
    private final RawHtmlProcessor rawHtmlProcessor = new RawHtmlProcessor();
    private final GameTokenProcessor gameTokenProcessor = new GameTokenProcessor();
    private final MarkdownProcessor markdownProcessor = new MarkdownProcessor();

    private final TorgMarkupService service = new TorgMarkupService(conditionalProcessor, entityProcessor,
            rawHtmlProcessor,
            new EntityBlockProcessor((area, slug) -> Optional.empty(), conditionalProcessor, entityProcessor,
                    rawHtmlProcessor, gameTokenProcessor, markdownProcessor),
            gameTokenProcessor, markdownProcessor);

    @ParameterizedTest
    @ValueSource(strings = {"span", "div", "p", "blockquote", "q"})
    void aValidLanguageSurvivesOnAnAllowedElement(final String element) {
        String html = service.render("[HTML:<" + element + " lang=\"de-DE\">Danke</" + element + ">]", Set.of());

        assertThat(html).contains("<" + element + " lang=\"de-DE\">Danke</" + element + ">");
    }

    @ParameterizedTest
    @ValueSource(strings = {"de\" onclick=", "x1234567890", "d", "de-", "de_DE", "de-toolongsubtag"})
    void anInvalidLanguageIsDropped(final String value) {
        String html = service.render("[HTML:<span lang='" + value + "'>Danke</span>]", Set.of());

        assertThat(html).contains("Danke").doesNotContain("lang=", "onclick");
    }

    @ParameterizedTest
    @ValueSource(strings = {"strong", "em", "h2", "li", "td", "a"})
    void aLanguageOnAnElementThatIsNotAllowedIsDropped(final String element) {
        String html = service.render("[HTML:<" + element + " lang=\"de\">Danke</" + element + ">]", Set.of());

        assertThat(html).contains("Danke").doesNotContain("lang=");
    }
}
