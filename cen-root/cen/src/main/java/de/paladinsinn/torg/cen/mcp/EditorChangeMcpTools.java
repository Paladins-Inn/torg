/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.ArticleDeletion;
import de.paladinsinn.torg.cen.application.port.in.ArticleDeletionCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.ArticleNotFoundException;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.mcp.dto.EditorArticleMcpDto;
import de.paladinsinn.torg.cen.mcp.dto.VariantMcpWriteDto;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * The changing MCP tools of the editor area of Core Earth News (ADR-065, ADR-070, ADR-071). Every tool names the article
 * and the {@code state} and {@code notice} that the caller read with {@code editor_article_get}; the use case refuses a
 * change if the article changed meanwhile ({@code conflict}). The use cases keep the scope of the editor and the rules of
 * the links and of the consents of the operatives.
 *
 * <p>Text that an AI assistant saves through MCP is AI output, so a saved variant records the AI flag, and the article
 * shows the AI label unless an editor hides it (ADR-071). Images come only from the address of another website, if the
 * remote import is on; MCP takes no binary upload (ADR-070).</p>
 */
@Slf4j
@Component
public class EditorChangeMcpTools {
    private static final String GROUP = EditorArticleMcpTools.GROUP;

    private final ArticleEditorQuery articles;
    private final ArticleEditorCommand editor;
    private final ArticleDeletionCommand deletion;
    private final ImageCommand images;
    private final RemoteImageImport remote;
    private final CenMcpMapper mapper;
    private final CenMcpSupport support;

    /**
     * @param articles the query of the editor.
     * @param editor   the commands of the editor.
     * @param deletion the deletion of articles.
     * @param images   the image function.
     * @param remote   the import of images from other websites, if it is on.
     * @param mapper   the mapper of the DTOs.
     * @param support  the support of the tools.
     */
    @SuppressWarnings("java:S107") // the ports, the image function, and the support of the tools
    public EditorChangeMcpTools(final ArticleEditorQuery articles, final ArticleEditorCommand editor,
                                final ArticleDeletionCommand deletion, final ImageCommand images,
                                final ObjectProvider<RemoteImageImport> remote, final CenMcpMapper mapper,
                                final CenMcpSupport support) {
        this.articles = articles;
        this.editor = editor;
        this.deletion = deletion;
        this.images = images;
        this.remote = remote.getIfAvailable();
        this.mapper = mapper;
        this.support = support;
    }

    /**
     * @param id      the id of the article.
     * @param state   the state the caller read.
     * @param notice  the notice the caller read.
     * @param variant the texts of the variant.
     * @return the changed article.
     */
    @McpTool(name = "editor_variant_save", description = "Saves the texts of one language variant of a news article "
            + "(a new language creates the variant). The variant records that it holds AI output. Needs the state "
            + "and notice read with editor_article_get.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.EDITOR, write = true, group = GROUP)
    public EditorArticleMcpDto editorVariantSave(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The state that editor_article_get showed, for example DRAFT.")
            final String state,
            @McpToolParam(description = "The notice that editor_article_get showed; empty for none.", required = false)
            final String notice,
            @McpToolParam(description = "The language and the texts; teaser and text in Markdown.")
            final VariantMcpWriteDto variant) {
        ArticleVariant saved = new ArticleVariant(CenMcpSupport.language(variant.language()), variant.title(),
                variant.teaser(), variant.text(), variant.titleImageAlt(), true);
        return change(id, caller -> editor.saveVariant(caller, id, CenMcpSupport.seen(state, notice), saved));
    }

    /**
     * @param id       the id of the article.
     * @param language the language of the variant.
     * @param state    the state the caller read.
     * @param notice   the notice the caller read.
     * @param confirm  the id of the article again.
     * @return the changed article.
     */
    @McpTool(name = "editor_variant_delete", description = "Deletes one language variant of a news article; the last "
            + "complete variant of a released article stays. Needs the state and notice read with editor_article_get "
            + "and confirm with the exact id of the article.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.EDITOR, write = true, confirm = "id",
            group = GROUP)
    public EditorArticleMcpDto editorVariantDelete(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The language: en, de, fr, or es.") final String language,
            @McpToolParam(description = "The state that editor_article_get showed.") final String state,
            @McpToolParam(description = "The notice that editor_article_get showed; empty for none.", required = false)
            final String notice,
            @McpToolParam(description = "The exact id of the article, to confirm.", required = false)
            final String confirm) {
        return change(id, caller -> editor.deleteVariant(caller, id, CenMcpSupport.seen(state, notice),
                CenMcpSupport.language(language)));
    }

    /**
     * @param id     the id of the article.
     * @param image  the id of an image of the article; empty for none.
     * @param state  the state the caller read.
     * @param notice the notice the caller read.
     * @return the changed article.
     */
    @McpTool(name = "editor_title_image_set", description = "Makes one of the images of a news article its title "
            + "image, or removes the title image. Needs the state and notice read with editor_article_get.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.EDITOR, write = true, group = GROUP)
    public EditorArticleMcpDto editorTitleImageSet(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The id of an image of the article; empty for no title image.",
                    required = false) final UUID image,
            @McpToolParam(description = "The state that editor_article_get showed.") final String state,
            @McpToolParam(description = "The notice that editor_article_get showed; empty for none.", required = false)
            final String notice) {
        return change(id, caller -> editor.setTitleImage(caller, id, CenMcpSupport.seen(state, notice), image));
    }

    /**
     * @param id     the id of the article.
     * @param url    the public https address of the image.
     * @param state  the state the caller read.
     * @param notice the notice the caller read.
     * @return the changed article with the new image.
     */
    @McpTool(name = "editor_image_import", description = "Downloads an image once from the public https address of "
            + "another website and adds it to a news article. Needs the state and notice read with "
            + "editor_article_get. Answers unavailable if the import is switched off.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = true))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.EDITOR, write = true, group = GROUP,
            openWorld = true)
    public EditorArticleMcpDto editorImageImport(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The public https address of the image.") final String url,
            @McpToolParam(description = "The state that editor_article_get showed.") final String state,
            @McpToolParam(description = "The notice that editor_article_get showed; empty for none.", required = false)
            final String notice) {
        if (remote == null) {
            throw McpToolException.unavailable();
        }
        return change(id, caller -> {
            String owner = owner(caller);
            UUID image = images.upload(remote.fetch(Objects.requireNonNullElse(url, "").strip()),
                    new ImageCaller(owner, false)).getId();
            try {
                return editor.attachImage(caller, id, CenMcpSupport.seen(state, notice), image);
            } catch (RuntimeException refused) {
                // An image that no article takes is deleted again, as on the editing page.
                images.delete(image, new ImageCaller(owner, true));
                throw refused;
            }
        });
    }

    /**
     * @param id      the id of the article.
     * @param image   the id of the image.
     * @param state   the state the caller read.
     * @param notice  the notice the caller read.
     * @param confirm the id of the image again.
     * @return the changed article.
     */
    @McpTool(name = "editor_image_remove", description = "Removes an image from a news article and deletes it. Needs "
            + "the state and notice read with editor_article_get and confirm with the exact id of the image.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.EDITOR, write = true, confirm = "image",
            group = GROUP)
    public EditorArticleMcpDto editorImageRemove(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The id of the image.") final UUID image,
            @McpToolParam(description = "The state that editor_article_get showed.") final String state,
            @McpToolParam(description = "The notice that editor_article_get showed; empty for none.", required = false)
            final String notice,
            @McpToolParam(description = "The exact id of the image, to confirm.", required = false)
            final String confirm) {
        return change(id, caller -> {
            // Only an image of this article in the scope of the caller is deleted; the use case refuses any other too.
            boolean attached = articles.article(caller, id).map(view -> view.article().images().contains(image))
                    .orElseThrow(() -> new ArticleNotFoundException(id));
            if (!attached) {
                throw McpToolException.notFound();
            }
            var changed = editor.detachImage(caller, id, CenMcpSupport.seen(state, notice), image);
            images.delete(image, new ImageCaller(owner(caller), true));
            return changed;
        });
    }

    /**
     * @param id     the id of the article.
     * @param hidden whether the AI label is hidden.
     * @param state  the state the caller read.
     * @param notice the notice the caller read.
     * @return the changed article.
     */
    @McpTool(name = "editor_ai_label_set", description = "Shows or hides the label for AI-assisted content of a news "
            + "article. Hide it only if the editor reviewed the text and takes the editorial responsibility. Needs the "
            + "state and notice read with editor_article_get.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.EDITOR, write = true, group = GROUP)
    public EditorArticleMcpDto editorAiLabelSet(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "True to hide the label, false to show it.") final boolean hidden,
            @McpToolParam(description = "The state that editor_article_get showed.") final String state,
            @McpToolParam(description = "The notice that editor_article_get showed; empty for none.", required = false)
            final String notice) {
        return change(id, caller -> editor.setAiLabelHidden(caller, id, CenMcpSupport.seen(state, notice), hidden));
    }

    /**
     * @param id     the id of the article.
     * @param state  the state the caller read.
     * @param notice the notice the caller read.
     * @return the released article.
     */
    @McpTool(name = "editor_article_release", description = "Releases a news article to the readers; it needs a "
            + "complete English variant. Needs the state and notice read with editor_article_get.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.EDITOR, write = true, group = GROUP)
    public EditorArticleMcpDto editorArticleRelease(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The state that editor_article_get showed.") final String state,
            @McpToolParam(description = "The notice that editor_article_get showed; empty for none.", required = false)
            final String notice) {
        return change(id, caller -> editor.release(caller, id, CenMcpSupport.seen(state, notice)));
    }

    /**
     * @param id      the id of the article.
     * @param confirm the id of the article again.
     * @return the withdrawn article.
     */
    @McpTool(name = "editor_article_withdraw", description = "Withdraws a released news article from the readers. "
            + "Needs confirm with the exact id of the article.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.EDITOR, write = true, confirm = "id",
            group = GROUP)
    public EditorArticleMcpDto editorArticleWithdraw(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The exact id of the article, to confirm.", required = false)
            final String confirm) {
        return change(id, caller -> editor.withdraw(caller, id));
    }

    /**
     * @param id     the id of the article.
     * @param state  the state the caller read.
     * @param notice the notice the caller read.
     * @return the changed article without the notice.
     */
    @McpTool(name = "editor_notice_acknowledge", description = "Removes the notice about a change of the DCIS object "
            + "of a news article. Needs the state and notice read with editor_article_get.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.EDITOR, write = true, group = GROUP)
    public EditorArticleMcpDto editorNoticeAcknowledge(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The state that editor_article_get showed.") final String state,
            @McpToolParam(description = "The notice that editor_article_get showed; empty for none.", required = false)
            final String notice) {
        return change(id, caller -> editor.acknowledgeNotice(caller, id, CenMcpSupport.seen(state, notice)));
    }

    /**
     * @param id      the id of the article.
     * @param state   the state the caller read.
     * @param notice  the notice the caller read.
     * @param confirm the id of the article again.
     * @return the deleted and the skipped articles.
     */
    @McpTool(name = "editor_article_delete", description = "Deletes a news article with its language variants and "
            + "images; no tool restores it. An article that changed since it was read is skipped. Needs the state and "
            + "notice read with editor_article_get and confirm with the exact id of the article.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
                    idempotentHint = true, openWorldHint = false))
    @McpAccess(value = McpAudience.PROFILE, policies = CenMcpPolicy.EDITOR, write = true, confirm = "id",
            group = GROUP)
    public ArticleDeletion editorArticleDelete(
            @McpToolParam(description = "The id of the article.") final UUID id,
            @McpToolParam(description = "The state that editor_article_get showed.") final String state,
            @McpToolParam(description = "The notice that editor_article_get showed; empty for none.", required = false)
            final String notice,
            @McpToolParam(description = "The exact id of the article, to confirm.", required = false)
            final String confirm) {
        EditorCaller caller = support.editor();
        ArticleDeletion done = deletion.delete(caller, Map.of(id, CenMcpSupport.seen(state, notice)));
        ImageCaller owner = new ImageCaller(owner(caller), true);
        for (UUID image : done.images()) {
            try {
                images.delete(image, owner);
            } catch (RuntimeException failure) {
                log.warn("Image of a deleted article stays. image={}", image, failure);
            }
        }
        return done;
    }

    /** Runs the change and reads the article again with its DCIS object, as the editor may see it now. */
    private EditorArticleMcpDto change(final UUID id, final Function<EditorCaller, ?> command) {
        EditorCaller caller = support.editor();
        command.apply(caller);
        return mapper.toArticle(articles.article(caller, id).orElseThrow(() -> new ArticleNotFoundException(id)));
    }

    private static String owner(final EditorCaller caller) {
        return Objects.toString(caller.profileId(), null);
    }
}
