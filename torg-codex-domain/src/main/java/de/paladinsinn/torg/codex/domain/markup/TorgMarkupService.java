/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;


import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

import java.util.Set;
import java.util.regex.Pattern;

public class TorgMarkupService {
    private static final PolicyFactory CATALOG_HTML = new HtmlPolicyBuilder()
            .allowElements("p", "br", "hr", "h1", "h2", "h3", "h4", "h5", "h6",
                    "ul", "ol", "li", "strong", "b", "em", "i", "u", "s", "del", "sub", "sup",
                    "pre", "code", "blockquote", "a", "span", "img", "table", "thead", "tbody", "tr", "td", "th")
            .allowUrlProtocols("https", "http", "mailto")
            .allowAttributes("href").onElements("a")
            .allowAttributes("title").onElements("a", "span")
            .allowAttributes("start").matching(Pattern.compile("[0-9]+")).onElements("ol")
            .allowAttributes("class").matching(Pattern.compile("entity-ref entity-ref-[a-z-]+")).onElements("a")
            .allowAttributes("class").matching(Pattern.compile("game-token game-token-[a-z0-9-]+")).onElements("span")
            .allowAttributes("class").matching(Pattern.compile("entity-block(?: entity-block-[a-z-]+)?(?: entity-block-locked)?")).onElements("table")
            .allowAttributes("colspan").matching(Pattern.compile("[0-9]+")).onElements("td", "th")
            // Catalog images are restricted to local static assets so content cannot load external resources.
            .allowAttributes("src").matching(Pattern.compile("/static/(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\\.(?:svg|webp|png)")).onElements("img")
            .allowAttributes("class").matching(Pattern.compile("icon|inline-image-small")).onElements("img")
            .allowAttributes("alt").onElements("img")
            .toFactory();

    private final ConditionalBlockProcessor conditionalProcessor;
    private final EntityReferenceProcessor entityProcessor;
    private final RawHtmlProcessor rawHtmlProcessor;
    private final EntityBlockProcessor entityBlockProcessor;
    private final GameTokenProcessor gameTokenProcessor;
    private final MarkdownProcessor markdownProcessor;

    /**
     * Creates a markup-rendering pipeline.
     *
     * @param conditionalProcessor the conditional-block processor
     * @param entityProcessor the entity-reference processor
     * @param rawHtmlProcessor the raw-HTML processor
     * @param entityBlockProcessor the entity-info-card processor ({@code [BLOCK:area:slug]}, ADR-030)
     * @param gameTokenProcessor the game-token processor
     * @param markdownProcessor the Markdown processor
     */
    public TorgMarkupService(
            ConditionalBlockProcessor conditionalProcessor,
            EntityReferenceProcessor entityProcessor,
            RawHtmlProcessor rawHtmlProcessor,
            EntityBlockProcessor entityBlockProcessor,
            GameTokenProcessor gameTokenProcessor,
            MarkdownProcessor markdownProcessor
) {
        this.conditionalProcessor = conditionalProcessor;
        this.entityProcessor = entityProcessor;
        this.rawHtmlProcessor = rawHtmlProcessor;
        this.entityBlockProcessor = entityBlockProcessor;
        this.gameTokenProcessor = gameTokenProcessor;
        this.markdownProcessor = markdownProcessor;
    }

    /**
     * Renders markup in its required processing order.
     *
     * @param rawText the markup to render
     * @param ownedProducts the owned product identifiers
     * @return the rendered HTML
     */
    public String render(String rawText, Set<String> ownedProducts) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }

        String result = rawText;
        result = conditionalProcessor.process(result, ownedProducts);
        result = entityProcessor.process(result);
        result = rawHtmlProcessor.process(result);
        result = entityBlockProcessor.process(result, ownedProducts);
        result = gameTokenProcessor.process(result);
        return CATALOG_HTML.sanitize(markdownProcessor.process(result));
    }
}
