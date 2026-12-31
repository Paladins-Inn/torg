/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery;
import de.paladinsinn.torg.cen.application.port.in.ArticleNotFoundException;
import de.paladinsinn.torg.cen.application.port.in.ArticlePreview;
import de.paladinsinn.torg.cen.application.port.in.DcisLinkOption;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.application.port.in.WorkList;
import de.paladinsinn.torg.cen.application.port.in.WorkListTab;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.mcp.dto.EditorArticleMcpDto;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * The reading MCP tools of the editor area of Core Earth News (ADR-065, ADR-070): the editors of a faction read the
 * work list, the articles with their variants and the copy of the DCIS object, the reader view of a variant, the DCIS
 * objects to link, and the change log of an article (ADR-066). The rule copies the editor area; the use cases keep the
 * scope of the editor, so an article of another faction answers {@code not_found}.
 */
@Component
@RequiredArgsConstructor
public class EditorArticleMcpTools {
    /** The group of the tools for {@code torg.mcp.tools.editor.enabled}. */
    public static final String GROUP = "editor";
    /** The most DCIS objects that one search delivers. */
    static final int MAX_LINKS = 20;

    private final ArticleEditorQuery articles;
    private final ArticleHistoryQuery history;
    private final CenMcpMapper mapper;
    private final CenMcpSupport support;

    /**
     * @return the factions whose articles the caller edits.
     */
    @McpTool(name = "editor_factions", description = "Lists the slugs of the factions whose news articles the caller "
            + "edits.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.EDITOR, group = GROUP)
    public List<String> editorFactions() {
        return articles.editableFactions(support.editor());
    }

    /**
     * @param faction the slug of the faction.
     * @param tab     the tab: {@code unpublished} or {@code published}.
     * @param kind    the kind of the DCIS objects; all if empty.
     * @param notice  whether only articles with a notice about their DCIS object are listed.
     * @param page    the page, counted from 1.
     * @param size    the page size.
     * @return a page of the work list with the number of articles in each state.
     */
    @McpTool(name = "editor_worklist", description = "Lists the news articles of a faction that the caller edits: "
            + "the drafts, articles in edit, and withdrawn articles (tab unpublished) or the released ones (tab "
            + "published), with the number of articles in each state.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.EDITOR, group = GROUP)
    @SuppressWarnings("java:S107") // a list takes its filter parameters
    public WorkList editorWorklist(
            @McpToolParam(description = "The slug of the faction.") final String faction,
            @McpToolParam(description = "The tab: unpublished (default) or published.", required = false)
            final String tab,
            @McpToolParam(description = "The kind of the DCIS objects, for example mission; all if empty.",
                    required = false) final String kind,
            @McpToolParam(description = "True for only the articles with a notice about their DCIS object.",
                    required = false) final Boolean notice,
            @McpToolParam(description = "The page, counted from 1.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        String slug = CenMcpSupport.text(faction);
        if (slug == null) {
            throw McpToolException.invalid("faction");
        }
        ArticleFilter filter = new ArticleFilter(slug, WorkListTab.of(tab).states(),
                CenMcpSupport.text(kind) == null ? null : CenMcpSupport.kind(kind), Boolean.TRUE.equals(notice));
        return articles.articles(support.editor(), filter, CenMcpSupport.page(page), CenMcpSupport.size(size));
    }

    /**
     * @param id the id of the article.
     * @return the article with its variants, its authors, the copy of its DCIS object, and the team.
     */
    @McpTool(name = "editor_article_get", description = "Shows a news article as an editor sees it: its state and "
            + "notice (which the changing tools need), its language variants with the AI flag, the switch of the AI "
            + "label, its authors, its images, the copy of its DCIS object, and the team of a debrief or report.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.EDITOR, group = GROUP)
    public EditorArticleMcpDto editorArticleGet(@McpToolParam(description = "The id of the article.") final UUID id) {
        return mapper.toArticle(view(support.editor(), id));
    }

    /**
     * @param id       the id of the article.
     * @param language the language of the stored variant.
     * @return the teaser and the article page as the readers would see the stored variant.
     */
    @McpTool(name = "editor_article_preview", description = "Shows a stored language variant of a news article as "
            + "the readers would see it after the release: the teaser and the article with its authors and AI label.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.EDITOR, group = GROUP)
    public ArticlePreview editorArticlePreview(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language) {
        EditorCaller caller = support.editor();
        Article article = view(caller, id).article();
        ArticleVariant variant = article.variants().get(CenMcpSupport.language(language));
        if (variant == null) {
            throw McpToolException.notFound();
        }
        return articles.preview(caller, id, variant, article.titleImage()).orElseThrow(McpToolException::notFound);
    }

    /**
     * @param text  the text searched in the names.
     * @param limit the most results.
     * @return the DCIS objects that an article of the caller may link.
     */
    @McpTool(name = "editor_dcis_links", description = "Searches the DCIS objects that an article of the caller may "
            + "link, with the address of each in the DCIS.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.EDITOR, group = GROUP)
    public List<DcisLinkOption> editorDcisLinks(
            @McpToolParam(description = "Text searched in the names.", required = false) final String text,
            @McpToolParam(description = "The most results, at most 20.", required = false) final Integer limit) {
        return articles.dcisLinks(support.editor(), text, limit == null ? MAX_LINKS : limit);
    }

    /**
     * @param id   the id of the article.
     * @param page the page, counted from 1.
     * @param size the page size.
     * @return the revisions of the article, the latest first, with the profile that made each.
     */
    @McpTool(name = "editor_article_revisions", description = "Lists the revisions of the change log of a news "
            + "article, the latest first.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.EDITOR, group = GROUP)
    public ArticleHistoryQuery.Revisions editorArticleRevisions(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The page, counted from 1.", required = false) final Integer page,
            @McpToolParam(description = "The page size, at most 100.", required = false) final Integer size) {
        return history.revisions(support.editor(), id, CenMcpSupport.page(page) - 1, CenMcpSupport.size(size))
                .orElseThrow(McpToolException::notFound);
    }

    /**
     * @param id       the id of the article.
     * @param revision the number of the revision.
     * @return the changed fields of the revision.
     */
    @McpTool(name = "editor_article_changes", description = "Shows the fields that a revision of a news article "
            + "changed, with the values before and after.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    @McpAccess(value = McpAudience.AUTHENTICATED, policies = CenMcpPolicy.EDITOR, group = GROUP)
    public ArticleHistoryQuery.Changes editorArticleChanges(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The number of the revision.") final long revision) {
        return history.changes(support.editor(), id, revision).orElseThrow(McpToolException::notFound);
    }

    private EditorArticleView view(final EditorCaller caller, final UUID id) {
        return articles.article(caller, id).orElseThrow(() -> new ArticleNotFoundException(id));
    }
}
