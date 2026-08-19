/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;


import java.util.Set;

public class TorgMarkupService {

    private final ConditionalBlockProcessor conditionalProcessor;
    private final EntityReferenceProcessor entityProcessor;
    private final RawHtmlProcessor rawHtmlProcessor;
    private final GameTokenProcessor gameTokenProcessor;
    private final MarkdownProcessor markdownProcessor;

    /**
     * Creates a markup-rendering pipeline.
     *
     * @param conditionalProcessor the conditional-block processor
     * @param entityProcessor the entity-reference processor
     * @param rawHtmlProcessor the raw-HTML processor
     * @param gameTokenProcessor the game-token processor
     * @param markdownProcessor the Markdown processor
     */
    public TorgMarkupService(
            ConditionalBlockProcessor conditionalProcessor,
            EntityReferenceProcessor entityProcessor,
            RawHtmlProcessor rawHtmlProcessor,
            GameTokenProcessor gameTokenProcessor,
            MarkdownProcessor markdownProcessor
    ) {
        this.conditionalProcessor = conditionalProcessor;
        this.entityProcessor = entityProcessor;
        this.rawHtmlProcessor = rawHtmlProcessor;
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
        result = gameTokenProcessor.process(result);
        result = markdownProcessor.process(result);
        return result;
    }
}
