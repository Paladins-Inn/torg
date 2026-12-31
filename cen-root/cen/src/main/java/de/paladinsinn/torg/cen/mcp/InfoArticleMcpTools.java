/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.mcp.dto.InfoArticleMcpDto;
import de.paladinsinn.torg.cen.mcp.dto.InfoArticleMcpSummaryDto;
import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.domain.article.Article;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * The MCP tools of the file-based articles of Core Earth News (ADR-054, ADR-070), for example {@code about}, the
 * changelog, and the legal texts: everyone reads them, like the pages below {@code /articles}.
 */
@Component
@RequiredArgsConstructor
public class InfoArticleMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.info-articles.enabled}. */
    public static final String GROUP = "info-articles";

    private final ArticleQuery articles;

    /**
     * @param language the language tag; English if empty.
     * @return the articles in the language.
     */
    @McpTool(name = "info_articles_list", description = "Lists the information articles of Core Earth News, for "
            + "example about, the changelog, and the legal texts. The news articles have tools of their own.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public List<InfoArticleMcpSummaryDto> infoArticlesList(
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language) {
        return articles.findAll(locale(language)).stream()
                .map(article -> new InfoArticleMcpSummaryDto(article.slug(), article.title(), tag(article))).toList();
    }

    /**
     * @param slug     the slug of the article.
     * @param language the language tag; English if empty.
     * @return the article with its Markdown text.
     */
    @McpTool(name = "info_article_get", description = "Shows an information article of Core Earth News with its "
            + "Markdown text.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public InfoArticleMcpDto infoArticleGet(
            @McpToolParam(description = "The slug of the article, for example about.") final String slug,
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language) {
        Article article = articles.findBySlug(slug, locale(language)).orElseThrow(McpToolException::notFound);
        return new InfoArticleMcpDto(article.slug(), article.title(), tag(article), article.text());
    }

    private static Locale locale(final String language) {
        return Locale.forLanguageTag(CenMcpSupport.language(language));
    }

    private static String tag(final Article article) {
        return article.language().toLanguageTag();
    }
}
