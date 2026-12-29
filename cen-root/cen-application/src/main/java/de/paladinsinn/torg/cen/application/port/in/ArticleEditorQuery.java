/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceRef;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Driving port of the editor pages (ADR-065). Drafts, notices, and source copies are visible to editors only, and only
 * for the factions of their roles.
 */
public interface ArticleEditorQuery {
    /**
     * @param caller the editor.
     * @return the factions that the editor edits, in the order of the catalogue.
     */
    List<String> editableFactions(EditorCaller caller);

    /**
     * @param caller the editor.
     * @param filter the faction and the filter of the work list.
     * @param page   the page, starting at 1; a page outside the list counts as the first or the last one.
     * @param size   the largest number of articles of a page, at least 1.
     * @return the page of the work list; an empty list if the editor does not edit the faction.
     */
    WorkList articles(EditorCaller caller, ArticleFilter filter, int page, int size);

    /**
     * @param caller   the editor.
     * @param articles the ids of articles, for example of a selection in the work list.
     * @return the articles that exist and that the editor edits, in the given order.
     */
    List<EditorArticleSummary> summaries(EditorCaller caller, Collection<UUID> articles);

    /**
     * @param caller  the editor.
     * @param article the id of the article.
     * @return the article with its source object; empty if missing or outside the scope of the editor.
     */
    Optional<EditorArticleView> article(EditorCaller caller, UUID article);

    /**
     * The unsaved content of the editing page as readers would see it after the release. Nothing is stored.
     *
     * @param caller     the editor.
     * @param article    the id of the article.
     * @param variant    the variant of the form.
     * @param titleImage the title image of the form; an image that is not attached counts as none.
     * @return the teaser and the detail view; empty if the article is missing or outside the scope of the editor.
     */
    Optional<ArticlePreview> preview(EditorCaller caller, UUID article, ArticleVariant variant, UUID titleImage);

    /**
     * The picker of the DCIS links: the received source objects that are not deleted, by a part of their name. An
     * editor sees only decision points, objects that are public in the DCIS, and objects of the factions of the editor,
     * so the picker discloses no unpublished object of another faction.
     *
     * @param caller the editor.
     * @param text   the part of the name; blank for every object.
     * @param limit  the largest number of options, at most 50.
     * @return the options; empty for a caller who edits no faction.
     */
    List<DcisLinkOption> dcisLinks(EditorCaller caller, String text, int limit);

    /**
     * Checks a pasted Torg Codex link without calling the Torg Codex.
     *
     * @param url the pasted URL.
     * @return {@code true} if the URL lies below the configured base URL of the Torg Codex.
     */
    boolean isCodexLink(String url);

    /**
     * @param source the key of a source object.
     * @return the address of its page in the DCIS.
     */
    String dcisUrl(SourceRef source);

    /**
     * @param variant a language variant, stored or not.
     * @return the operatives that readers of the variant can follow a link to.
     */
    Set<SourceRef> linkedOperatives(ArticleVariant variant);
}
