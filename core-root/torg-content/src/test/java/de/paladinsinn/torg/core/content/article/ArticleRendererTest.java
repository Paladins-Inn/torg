/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The article renderer (ADR-054) turns plain Markdown into HTML and removes everything that the policy does not allow.
 */
class ArticleRendererTest {
    private final ArticleRenderer renderer = new ArticleRenderer();

    @Test
    void rendersMarkdownToHtml() {
        String html = renderer.render("## Heading\n\nSome **bold** text with a [link](https://example.org).\n");

        assertThat(html).contains("<h2>Heading</h2>", "<strong>bold</strong>", "<a href=\"https://example.org\"");
    }

    @Test
    void readsBulletPointsAsListItems() {
        String html = renderer.render("• one\n• two\n");

        assertThat(html).contains("<ul>", "<li>one</li>", "<li>two</li>");
    }

    @Test
    void removesScriptsEventHandlersAndUnknownProtocols() {
        String html = renderer.render("<script>alert(1)</script>\n\n<p onclick=\"x()\">text</p>\n\n[bad](javascript:alert(1))\n");

        assertThat(html).doesNotContain("script", "alert", "onclick", "javascript").contains("text");
    }

    @Test
    void anEmptyOrMissingTextRendersEmpty() {
        assertThat(renderer.render(null)).isEmpty();
        assertThat(renderer.render("")).isEmpty();
    }
}
