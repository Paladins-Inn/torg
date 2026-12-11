/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders {@code [BLOCK:area:slug]} tokens as an inline entity info card: a few key attributes
 * (e.g. "Attributes &amp; Defenses" for a Threat) or, when the referenced entry has none, its
 * primary descriptive text (ADR-030).
 *
 * <p>DRM is never decided here. {@link #resolver} alone determines whether the caller may see the
 * referenced entry's content, by applying the exact same mechanism as the entry's own detail page
 * (constitution Section V); this processor only renders the {@link BlockContentResolver.BlockContent}
 * it is given, or a locked purchase teaser when told to.
 *
 * <p>Field and prose values are rendered through a private sub-pipeline (conditional blocks,
 * entity references, raw HTML, game tokens, Markdown) that deliberately excludes this processor
 * itself, so a referenced entry's own text can never trigger a nested {@code [BLOCK:]} expansion.
 *
 * <p>An unresolved token (unrecognized area tag or no matching entry) always renders a small,
 * visible "Unknown area: slug" marker rather than silently vanishing, so authoring mistakes stay
 * discoverable (the same philosophy {@link GameTokenProcessor} already applies to unknown tokens).
 */
public class EntityBlockProcessor {

    private static final Pattern BLOCK_TOKEN = Pattern.compile(
            "\\[(?i:BLOCK):([a-z][-a-z]*):([a-z0-9][-a-z0-9]*)]");

    private final BlockContentResolver resolver;
    private final ConditionalBlockProcessor conditionalProcessor;
    private final EntityReferenceProcessor entityProcessor;
    private final RawHtmlProcessor rawHtmlProcessor;
    private final GameTokenProcessor gameTokenProcessor;
    private final MarkdownProcessor markdownProcessor;

    /**
     * Creates a processor that resolves tokens via {@code resolver} and renders any markup field
     * through its own isolated sub-pipeline built from the given processors.
     *
     * @param resolver              resolves a token to its content, applying the entry's DRM rule
     * @param conditionalProcessor  sub-pipeline stage for {@code <IF:>} blocks
     * @param entityProcessor       sub-pipeline stage for {@code <type:id>} references
     * @param rawHtmlProcessor      sub-pipeline stage for {@code [HTML:]} blocks
     * @param gameTokenProcessor    sub-pipeline stage for {@code [token]} badges
     * @param markdownProcessor     sub-pipeline stage for standard Markdown
     */
    public EntityBlockProcessor(
            BlockContentResolver resolver,
            ConditionalBlockProcessor conditionalProcessor,
            EntityReferenceProcessor entityProcessor,
            RawHtmlProcessor rawHtmlProcessor,
            GameTokenProcessor gameTokenProcessor,
            MarkdownProcessor markdownProcessor) {
        this.resolver = resolver;
        this.conditionalProcessor = conditionalProcessor;
        this.entityProcessor = entityProcessor;
        this.rawHtmlProcessor = rawHtmlProcessor;
        this.gameTokenProcessor = gameTokenProcessor;
        this.markdownProcessor = markdownProcessor;
    }

    /**
     * Replaces every {@code [BLOCK:area:slug]} token with a rendered entity info card.
     *
     * @param text          the markup to process
     * @param ownedProducts the owned product identifiers, forwarded unchanged to the sub-pipeline's conditional-block stage
     * @return the processed markup
     */
    public String process(String text, Set<String> ownedProducts) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        Matcher matcher = BLOCK_TOKEN.matcher(text);
        StringBuilder result = new StringBuilder();

        while (matcher.find()) {
            String areaTag = matcher.group(1);
            String slug = matcher.group(2);

            Optional<BlockContentResolver.BlockContent> content = resolver.resolve(areaTag, slug);
            String replacement = content
                    .map(c -> renderCard(areaTag, c, ownedProducts))
                    .orElseGet(() -> renderUnknown(areaTag, slug));
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);

        return result.toString();
    }

    private String renderCard(String areaTag, BlockContentResolver.BlockContent content, Set<String> ownedProducts) {
        StringBuilder html = new StringBuilder();
        String cssClass = "entity-block entity-block-" + areaTag + (content.locked() ? " entity-block-locked" : "");
        html.append("<table class=\"").append(cssClass).append("\">");
        html.append("<thead><tr><th colspan=\"2\"><a href=\"").append(escapeAttribute(content.detailPath()))
                .append("\">").append(escapeHtml(content.title())).append("</a></th></tr></thead>");
        html.append("<tbody>");

        if (content.locked()) {
            html.append("<tr><td colspan=\"2\">Requires: ")
                    .append(escapeHtml(String.join(", ", content.requiredProductLabels())))
                    .append("</td></tr>");
        } else if (!content.fields().isEmpty()) {
            for (BlockContentResolver.Field field : content.fields()) {
                html.append("<tr><td>").append(escapeHtml(field.label())).append("</td><td>");
                html.append(renderValue(field, ownedProducts));
                html.append("</td></tr>");
            }
        } else if (content.proseRawMarkup() != null) {
            html.append("<tr><td colspan=\"2\">").append(renderSubPipeline(content.proseRawMarkup(), ownedProducts)).append("</td></tr>");
        }

        html.append("</tbody></table>");
        return html.toString();
    }

    private String renderValue(BlockContentResolver.Field field, Set<String> ownedProducts) {
        if (field.isMarkup()) {
            return renderSubPipeline(field.rawValue(), ownedProducts);
        }
        return escapeHtml(field.rawValue());
    }

    private String renderSubPipeline(String rawMarkup, Set<String> ownedProducts) {
        String rendered = rawMarkup == null ? "" : rawMarkup;
        rendered = conditionalProcessor.process(rendered, ownedProducts);
        rendered = entityProcessor.process(rendered);
        rendered = rawHtmlProcessor.process(rendered);
        rendered = gameTokenProcessor.process(rendered);
        return markdownProcessor.process(rendered);
    }

    private String renderUnknown(String areaTag, String slug) {
        return "<table class=\"entity-block entity-block-unknown\"><tbody><tr><td>Unknown "
                + escapeHtml(areaTag) + ": " + escapeHtml(slug) + "</td></tr></tbody></table>";
    }

    private static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static String escapeAttribute(String value) {
        return escapeHtml(value);
    }
}
