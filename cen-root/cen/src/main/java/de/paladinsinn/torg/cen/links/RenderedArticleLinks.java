/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.links;

import de.paladinsinn.torg.cen.application.port.out.ArticleLinks;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.web.CenArticleImageResolver;
import de.paladinsinn.torg.core.content.article.ArticleRenderContext;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import org.springframework.web.util.HtmlUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Reads the links from the sanitised HTML of the renderer of the pages (ADR-054, ADR-065), so an address counts exactly
 * if a reader can follow it. The title is plain text and holds no link. No image is resolved: it holds no link, and its
 * alternative text only adds text.
 */
public class RenderedArticleLinks implements ArticleLinks {
    /** The sanitiser writes every attribute in double quotes and escapes the double quotes of every text. */
    private static final Pattern HREF = Pattern.compile("\\shref=\"([^\"]*)\"");
    private static final ArticleRenderContext WITHOUT_IMAGES =
            new ArticleRenderContext("", Map.of(CenArticleImageResolver.IMAGES, ""));

    private final ArticleRenderer renderer;

    /**
     * @param renderer the renderer and sanitiser of the pages.
     */
    public RenderedArticleLinks(final ArticleRenderer renderer) {
        this.renderer = Objects.requireNonNull(renderer, "renderer");
    }

    @Override
    public List<String> addresses(final ArticleVariant variant) {
        return Stream.of(variant.teaser(), variant.text())
                .map(markdown -> renderer.render(markdown, WITHOUT_IMAGES))
                .flatMap(html -> HREF.matcher(html).results())
                .map(found -> HtmlUtils.htmlUnescape(found.group(1)))
                .toList();
    }
}
