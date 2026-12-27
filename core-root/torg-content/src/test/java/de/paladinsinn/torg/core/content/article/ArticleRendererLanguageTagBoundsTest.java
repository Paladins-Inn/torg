/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Guards the bounds of the language tag of the sanitiser: an over-long {@code lang} value is dropped without an
 * exception and quickly, so article content cannot exhaust the stack of the matcher; a tag with more than eight
 * subtags is dropped; the longest accepted tag survives.
 */
class ArticleRendererLanguageTagBoundsTest {
    private final ArticleRenderer renderer = new ArticleRenderer();

    private String render(final String value) {
        return renderer.render("Text <span lang=\"" + value + "\">Danke</span> more");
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
