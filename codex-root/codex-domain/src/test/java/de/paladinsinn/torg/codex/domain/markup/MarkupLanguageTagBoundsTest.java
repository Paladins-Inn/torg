/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Guards the bounds of the language tag of the sanitizer: an over-long {@code lang} value is dropped without an
 * exception and quickly, so author content cannot exhaust the stack of the matcher; a tag with more than eight subtags
 * is dropped; the longest accepted tag survives.
 */
class MarkupLanguageTagBoundsTest {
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

    private String render(final String value) {
        return service.render("[HTML:<span lang=\"" + value + "\">Danke</span>]", Set.of());
    }

    @Test
    void aHugeValueIsDroppedQuicklyAndWithoutAnException() {
        String huge = "de" + "-aa".repeat(50_000);

        String html = assertTimeoutPreemptively(Duration.ofSeconds(10), () -> render(huge));

        assertThat(html).contains("Danke").doesNotContain("lang=");
    }

    @Test
    void aTagWithNineSubtagsIsDropped() {
        assertThat(render("de" + "-aa".repeat(9))).contains("Danke").doesNotContain("lang=");
    }

    @Test
    void aTagWithEightSubtagsWithinTheLengthLimitSurvives() {
        String tag = "de" + "-aa".repeat(8);

        assertThat(render(tag)).contains("<span lang=\"" + tag + "\">Danke</span>");
    }

    @Test
    void aValidTagLongerThanTheLengthLimitIsDropped() {
        String longest = "de-abcdefgh-abcdefgh-abcdefgh-abcde";
        assertThat(longest).hasSize(35);
        assertThat(render(longest)).contains("<span lang=\"" + longest + "\">");
        assertThat(render(longest + "f")).contains("Danke").doesNotContain("lang=");
    }
}
