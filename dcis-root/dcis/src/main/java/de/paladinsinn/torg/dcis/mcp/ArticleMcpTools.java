/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.domain.article.Article;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.dcis.mcp.dto.ArticleMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.ArticleMcpSummaryDto;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * The MCP tools of the file-based articles of the DCIS (ADR-054, ADR-070), public like the pages below
 * {@code /articles}.
 */
@Component
@RequiredArgsConstructor
public class ArticleMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.articles.enabled}. */
    public static final String GROUP = "articles";

    private final ArticleQuery articles;

    /**
     * @param language the language tag; English if empty.
     * @return the articles in the language.
     */
    @McpTool(name = "articles_list", description = "Lists the articles of the DCIS, for example the home article, "
            + "the changelog, and the legal texts.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public List<ArticleMcpSummaryDto> articlesList(
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language) {
        return articles.findAll(locale(language)).stream()
                .map(article -> new ArticleMcpSummaryDto(article.slug(), article.title(), tag(article))).toList();
    }

    /**
     * @param slug     the slug of the article.
     * @param language the language tag; English if empty.
     * @return the article with its Markdown text.
     */
    @McpTool(name = "article_get", description = "Shows an article of the DCIS with its Markdown text.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public ArticleMcpDto articleGet(
            @McpToolParam(description = "The slug of the article.") final String slug,
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language) {
        Article article = articles.findBySlug(slug, locale(language)).orElseThrow(McpToolException::notFound);
        return new ArticleMcpDto(article.slug(), article.title(), tag(article), article.text());
    }

    private static Locale locale(final String language) {
        return DcisMcpSupport.text(language) == null ? Locale.ENGLISH : Locale.forLanguageTag(language.trim());
    }

    private static String tag(final Article article) {
        return article.language().toLanguageTag();
    }
}
