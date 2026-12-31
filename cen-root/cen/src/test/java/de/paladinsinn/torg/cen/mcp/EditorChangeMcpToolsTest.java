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
import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.mcp.dto.VariantMcpWriteDto;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The changing editor tools pass the shown state to the commands, record the AI flag of a saved variant, keep the images
 * of the article consistent, and answer with the article as the editor sees it afterwards.
 */
class EditorChangeMcpToolsTest {
    private static final String FACTION = "synthetic-faction";
    private static final UUID ID = UUID.fromString("5e0e0000-0003-4000-8000-000000000051");
    private static final UUID PROFILE = UUID.fromString("5e0e0000-0003-4000-8000-000000000052");
    private static final UUID IMAGE = UUID.fromString("5e0e0000-0003-4000-8000-000000000053");
    private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");
    private static final EditorCaller EDITOR = new EditorCaller(PROFILE, false, Set.of(FACTION));
    private static final SeenArticle DRAFT = new SeenArticle(ArticleState.DRAFT, null);
    private static final ImageCaller PRIVILEGED = new ImageCaller(PROFILE.toString(), true);

    private final ArticleEditorQuery articles = mock(ArticleEditorQuery.class);
    private final ArticleEditorCommand editor = mock(ArticleEditorCommand.class);
    private final ArticleDeletionCommand deletion = mock(ArticleDeletionCommand.class);
    private final ImageCommand images = mock(ImageCommand.class);
    private final RemoteImageImport remote = mock(RemoteImageImport.class);
    private final CenMcpSupport support = mock(CenMcpSupport.class);
    private final Article article = Article.draft(ID, FACTION, new SourceRef(SourceKind.MISSION, UUID.randomUUID()),
            new ArticleVariant("en", "SYN", "SYN teaser", "SYN text"), NOW);

    private EditorChangeMcpTools tools;

    @SuppressWarnings("unchecked")
    private EditorChangeMcpTools tools(final RemoteImageImport available) {
        ObjectProvider<RemoteImageImport> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(available);
        return new EditorChangeMcpTools(articles, editor, deletion, images, provider, new CenMcpMapperImpl(),
                support);
    }

    @BeforeEach
    void setUp() {
        when(support.editor()).thenReturn(EDITOR);
        when(articles.article(EDITOR, ID)).thenReturn(Optional.of(new EditorArticleView(article, null, null)));
        tools = tools(remote);
    }

    @Test
    void aSavedVariantRecordsTheAiFlag() {
        assertThat(tools.editorVariantSave(ID, "draft", null,
                new VariantMcpWriteDto("DE", "SYN Titel", "SYN", "SYN", null)).id()).isEqualTo(ID);

        verify(editor).saveVariant(EDITOR, ID, DRAFT, new ArticleVariant("de", "SYN Titel", "SYN", "SYN", "", true));
    }

    @Test
    void theVariantsTheTitleImageTheLabelTheReleaseAndTheNotice() {
        SeenArticle noticed = new SeenArticle(ArticleState.IN_EDIT, SourceNotice.SOURCE_CHANGED);

        tools.editorVariantDelete(ID, "fr", "DRAFT", null, ID.toString());
        tools.editorTitleImageSet(ID, IMAGE, "DRAFT", "");
        tools.editorAiLabelSet(ID, true, "DRAFT", null);
        tools.editorArticleRelease(ID, "DRAFT", null);
        tools.editorArticleWithdraw(ID, ID.toString());
        tools.editorNoticeAcknowledge(ID, "IN_EDIT", "SOURCE_CHANGED");

        verify(editor).deleteVariant(EDITOR, ID, DRAFT, "fr");
        verify(editor).setTitleImage(EDITOR, ID, DRAFT, IMAGE);
        verify(editor).setAiLabelHidden(EDITOR, ID, DRAFT, true);
        verify(editor).release(EDITOR, ID, DRAFT);
        verify(editor).withdraw(EDITOR, ID);
        verify(editor).acknowledgeNotice(EDITOR, ID, noticed);
    }

    @Test
    void anArticleThatIsGoneAfterTheChangeAnswersLikeAMissingOne() {
        when(articles.article(EDITOR, ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tools.editorArticleRelease(ID, "DRAFT", null))
                .isInstanceOf(ArticleNotFoundException.class);
    }

    @Test
    void anImportedImageIsAttachedOrDeletedAgain() {
        byte[] data = {1, 2, 3};
        Image image = mock(Image.class);
        when(image.getId()).thenReturn(IMAGE);
        when(remote.fetch("https://example.org/syn.png")).thenReturn(data);
        when(images.upload(data, new ImageCaller(PROFILE.toString(), false))).thenReturn(image);

        tools.editorImageImport(ID, " https://example.org/syn.png ", "DRAFT", null);
        verify(editor).attachImage(EDITOR, ID, DRAFT, IMAGE);
        verify(images, never()).delete(any(), any());

        when(editor.attachImage(EDITOR, ID, DRAFT, IMAGE)).thenThrow(new ArticleRuleException(
                ArticleRuleException.STATE));
        assertThatThrownBy(() -> tools.editorImageImport(ID, "https://example.org/syn.png", "DRAFT", null))
                .isInstanceOf(ArticleRuleException.class);
        verify(images).delete(IMAGE, PRIVILEGED);
    }

    @Test
    void withoutTheRemoteImportTheImportIsUnavailable() {
        EditorChangeMcpTools without = tools(null);

        assertThat(catchThrowableOfType(McpToolException.class,
                () -> without.editorImageImport(ID, null, "DRAFT", null)).getCode())
                .isEqualTo(McpErrorCode.UNAVAILABLE);
        when(remote.fetch("")).thenThrow(new IllegalArgumentException("x"));
        assertThatThrownBy(() -> tools.editorImageImport(ID, null, "DRAFT", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aRemovedImageIsDeletedOnlyAfterItIsDetached() {
        Article withImage = article.attachImage(IMAGE, NOW);
        when(articles.article(EDITOR, ID)).thenReturn(Optional.of(new EditorArticleView(withImage, null, null)));
        when(editor.detachImage(EDITOR, ID, DRAFT, IMAGE)).thenReturn(withImage.detachImage(IMAGE, NOW));

        tools.editorImageRemove(ID, IMAGE, "DRAFT", null, IMAGE.toString());
        verify(images).delete(IMAGE, PRIVILEGED);

        when(editor.detachImage(EDITOR, ID, DRAFT, IMAGE)).thenThrow(new ArticleRuleException(
                ArticleRuleException.STATE));
        assertThatThrownBy(() -> tools.editorImageRemove(ID, IMAGE, "DRAFT", null, IMAGE.toString()))
                .isInstanceOf(ArticleRuleException.class);
        verify(images, times(1)).delete(IMAGE, PRIVILEGED);
    }

    @Test
    void anImageOfAnotherArticleIsNeverDeleted() {
        // The image of an article of another faction: this article, with the real domain object, does not hold it.
        UUID foreign = UUID.randomUUID();

        assertThat(catchThrowableOfType(McpToolException.class,
                () -> tools.editorImageRemove(ID, foreign, "DRAFT", null, foreign.toString())).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
        assertThatThrownBy(() -> article.detachImage(foreign, NOW)).isInstanceOf(ArticleRuleException.class);
        verify(editor, never()).detachImage(any(), any(), any(), any());
        verify(images, never()).delete(eq(foreign), any());

        UUID missing = UUID.randomUUID();
        when(articles.article(EDITOR, missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> tools.editorImageRemove(missing, foreign, "DRAFT", null, foreign.toString()))
                .isInstanceOf(ArticleNotFoundException.class);
        verify(images, never()).delete(eq(foreign), any());
    }

    @Test
    void aDeletedArticleTakesItsImagesAlongAndAFailedImageStopsNothing() {
        UUID kept = UUID.randomUUID();
        ArticleDeletion done = new ArticleDeletion(List.of(ID), List.of(), List.of(kept, IMAGE));
        when(deletion.delete(EDITOR, Map.of(ID, DRAFT))).thenReturn(done);
        doThrow(new IllegalStateException("x")).when(images).delete(kept, PRIVILEGED);

        assertThat(tools.editorArticleDelete(ID, "DRAFT", null, ID.toString())).isSameAs(done);
        verify(images).delete(IMAGE, PRIVILEGED);
    }
}
