/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;

import java.util.List;
import java.util.UUID;

/**
 * Driving port of the editors (ADR-065): the last save wins, and no command takes the version of an
 * article. An article of a faction that the editor does not edit answers like a missing one. The commands throw
 * {@link ArticleNotFoundException} for a missing article or one outside the scope of the editor,
 * {@link ConcurrentArticleChangeException} if its state is another one than the page of the editor showed, and
 * {@link de.paladinsinn.torg.cen.domain.ArticleRuleException} if the command violates a rule of the articles.
 */
public interface ArticleEditorCommand {
    /**
     * Creates or replaces the variant of a language.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @param seen    the page of the editor; another state or notice than it showed refuses the change.
     * @param variant the variant.
     * @return the changed article.
     */
    Article saveVariant(EditorCaller caller, UUID article, SeenArticle seen, ArticleVariant variant);

    /**
     * Saves several language versions and the title image as one change (ADR-071): all or nothing, with one event.
     *
     * @param caller     the editor.
     * @param article    the id of the article.
     * @param seen       the page of the editor; another state or notice than it showed refuses the change.
     * @param variants   the language versions to store; empty to store only the title image.
     * @param titleImage the title image, or {@code null} for none.
     * @return the changed article.
     */
    Article saveContents(EditorCaller caller, UUID article, SeenArticle seen, List<ArticleVariant> variants,
                         UUID titleImage);

    /**
     * Saves the form of the editing page in one step: the title image and the variant of a language.
     *
     * @param caller     the editor.
     * @param article    the id of the article.
     * @param seen       the page of the editor; another state or notice than it showed refuses the change.
     * @param variant    the variant, with the alternative text of the title image.
     * @param titleImage one of the attached images, or {@code null} for none; another title image than before removes
     *                   the alternative texts of the other languages.
     * @return the changed article.
     */
    Article saveContent(EditorCaller caller, UUID article, SeenArticle seen, ArticleVariant variant, UUID titleImage);

    /**
     * Deletes the variant of a language. The last variant of an article and the last complete variant of a released
     * article stay.
     *
     * @param caller   the editor.
     * @param article  the id of the article.
     * @param seen     the page of the editor; another state or notice than it showed refuses the change.
     * @param language the language code of the variant.
     * @return the changed article.
     */
    Article deleteVariant(EditorCaller caller, UUID article, SeenArticle seen, String language);

    /**
     * Attaches an image of the shared image function (ADR-042).
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @param seen    the page of the editor; another state or notice than it showed refuses the change.
     * @param image   the id of the image.
     * @return the changed article.
     */
    Article attachImage(EditorCaller caller, UUID article, SeenArticle seen, UUID image);

    /**
     * Detaches an image.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @param seen    the page of the editor; another state or notice than it showed refuses the change.
     * @param image   the id of the image.
     * @return the changed article.
     */
    Article detachImage(EditorCaller caller, UUID article, SeenArticle seen, UUID image);

    /**
     * Sets the title image.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @param seen    the page of the editor; another state or notice than it showed refuses the change.
     * @param image   one of the attached images, or {@code null} for none.
     * @return the changed article.
     */
    Article setTitleImage(EditorCaller caller, UUID article, SeenArticle seen, UUID image);

    /**
     * Releases the article for publication.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @param seen    the page of the editor; another state or notice than it showed refuses the release.
     * @return the released article.
     */
    Article release(EditorCaller caller, UUID article, SeenArticle seen);

    /**
     * Withdraws a released article.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @return the withdrawn article.
     */
    Article withdraw(EditorCaller caller, UUID article);

    /**
     * Turns the AI label of the article off or on (ADR-071). An editor who reviewed the text and takes the editorial
     * responsibility may hide the label.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @param seen    the page of the editor; another state or notice than it showed refuses the change.
     * @param hidden  whether the label is hidden.
     * @return the changed article.
     */
    Article setAiLabelHidden(EditorCaller caller, UUID article, SeenArticle seen, boolean hidden);

    /**
     * Removes the notice about the source object.
     *
     * @param caller  the editor.
     * @param article the id of the article.
     * @param seen    the page of the editor; only the notice that it showed goes.
     * @return the article without notice.
     */
    Article acknowledgeNotice(EditorCaller caller, UUID article, SeenArticle seen);
}
