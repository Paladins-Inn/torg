/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.application.port.in.CategoryView;
import de.paladinsinn.torg.cen.application.port.in.MainPageView;
import de.paladinsinn.torg.cen.application.port.in.NewsQuery;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

/**
 * The MCP tools of the readers of Core Earth News (ADR-065, ADR-070): everyone reads the released news articles of a
 * faction, like the public pages. An article names its authors and whether it carries the AI label (ADR-071). A news
 * article is in Markdown; an image is at {@code /images/<id>}.
 */
@Component
@RequiredArgsConstructor
public class NewsMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.news.enabled}. */
    public static final String GROUP = "news";
    /** The violation of a date that is no ISO 8601 date. */
    static final String DATE = "date";

    private final NewsQuery news;

    /**
     * @return the slugs of the factions whose news CEN shows.
     */
    @McpTool(name = "news_factions", description = "Lists the slugs of the factions whose news Core Earth News shows, "
            + "for example delphi-council.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public List<String> newsFactions() {
        return news.factions();
    }

    /**
     * @return the current Core Earth Date of the campaign.
     */
    @McpTool(name = "news_current_ced", description = "Shows the current Core Earth Date of the campaign as an "
            + "ISO 8601 date.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public String newsCurrentCed() {
        return news.currentCed().toString();
    }

    /**
     * @param faction  the slug of the faction.
     * @param language the language tag.
     * @return the main page of the faction.
     */
    @McpTool(name = "news_main_page", description = "Shows the main page of the news of a faction: the ticker, the "
            + "lead article, the notes to operatives, the decision points, and the latest activities.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public MainPageView newsMainPage(
            @McpToolParam(description = "The slug of the faction, for example delphi-council.") final String faction,
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language) {
        return news.mainPage(faction, CenMcpSupport.language(language)).orElseThrow(McpToolException::notFound);
    }

    /**
     * @param faction  the slug of the faction.
     * @param kind     the kind of the articles.
     * @param language the language tag.
     * @param page     the page, counted from 1.
     * @param size     the page size.
     * @return a page of the released articles of the kind, the latest release first.
     */
    @McpTool(name = "news_category", description = "Lists the released news articles of one kind of a faction, the "
            + "latest release first.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public CategoryView newsCategory(
            @McpToolParam(description = "The slug of the faction.") final String faction,
            @McpToolParam(description = "The kind: note-to-operatives, mission, decision-point, report, briefing, "
                    + "operative, or debrief.") final String kind,
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language,
            @McpToolParam(description = "The page, counted from 1.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return news.category(faction, CenMcpSupport.kind(kind), CenMcpSupport.language(language),
                CenMcpSupport.page(page), CenMcpSupport.size(size)).orElseThrow(McpToolException::notFound);
    }

    /**
     * @param faction  the slug of the faction.
     * @param kind     the kind of the articles.
     * @param language the language tag.
     * @param from     the first Core Earth Date.
     * @param to       the Core Earth Date after the last one.
     * @return the released articles of the kind in the period, in the order of their Core Earth Date.
     */
    @McpTool(name = "news_calendar", description = "Lists the released news articles of one kind of a faction whose "
            + "Core Earth Date lies in a period, in the order of the date.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public List<ArticleTeaser> newsCalendar(
            @McpToolParam(description = "The slug of the faction.") final String faction,
            @McpToolParam(description = "The kind, for example mission.") final String kind,
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language,
            @McpToolParam(description = "The first Core Earth Date (ISO 8601 date).") final String from,
            @McpToolParam(description = "The Core Earth Date after the last one (ISO 8601 date).") final String to) {
        return news.calendar(faction, CenMcpSupport.kind(kind), CenMcpSupport.language(language), date(from),
                date(to)).orElseThrow(McpToolException::notFound);
    }

    /**
     * @param id       the id of the article.
     * @param faction  the slug of the faction whose pages show it; the faction of the article if empty.
     * @param language the language tag.
     * @return the released article with its authors and the AI label.
     */
    @McpTool(name = "news_article", description = "Shows a released news article with its Markdown text, its "
            + "authors, and whether it carries the label for AI-assisted content. Another language answers if the "
            + "wanted one is missing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(group = GROUP)
    public ArticleDetailView newsArticle(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The slug of the faction whose pages show the article; the faction of the "
                    + "article if empty.", required = false) final String faction,
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language) {
        return news.article(id, CenMcpSupport.text(faction), CenMcpSupport.language(language)).orElseThrow(McpToolException::notFound);
    }

    private static LocalDate date(final String value) {
        try {
            return LocalDate.parse(value == null ? "" : value.strip());
        } catch (DateTimeParseException invalid) {
            throw McpToolException.invalid(DATE);
        }
    }
}
