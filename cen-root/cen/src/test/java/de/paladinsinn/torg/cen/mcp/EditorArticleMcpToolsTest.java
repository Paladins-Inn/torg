/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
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
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The reading editor tools pass the editor of the request to the use cases, which keep the scope.
 */
class EditorArticleMcpToolsTest {
    private static final String FACTION = "synthetic-faction";
    private static final UUID ID = UUID.fromString("5e0e0000-0003-4000-8000-000000000041");
    private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");
    private static final EditorCaller EDITOR = new EditorCaller(UUID.randomUUID(), false, Set.of(FACTION));

    private final ArticleEditorQuery articles = mock(ArticleEditorQuery.class);
    private final ArticleHistoryQuery history = mock(ArticleHistoryQuery.class);
    private final CenMcpSupport support = mock(CenMcpSupport.class);
    private final EditorArticleMcpTools tools = new EditorArticleMcpTools(articles, history, new CenMcpMapperImpl(),
            support);
    private final Article article = Article.draft(ID, FACTION, new SourceRef(SourceKind.MISSION, UUID.randomUUID()),
            new ArticleVariant("en", "SYN", "SYN teaser", "SYN text"), NOW);

    @BeforeEach
    void setUp() {
        when(support.editor()).thenReturn(EDITOR);
        when(articles.article(EDITOR, ID)).thenReturn(Optional.of(new EditorArticleView(article, null, null)));
    }

    @Test
    void theFactionsAndTheWorkListOfTheEditor() {
        when(articles.editableFactions(EDITOR)).thenReturn(List.of(FACTION));
        WorkList published = mock(WorkList.class);
        WorkList unpublished = mock(WorkList.class);
        when(articles.articles(EDITOR, new ArticleFilter(FACTION, WorkListTab.PUBLISHED.states(), SourceKind.REPORT,
                true), 2, 50)).thenReturn(published);
        when(articles.articles(EDITOR, new ArticleFilter(FACTION, WorkListTab.UNPUBLISHED.states(), null, false), 1,
                20)).thenReturn(unpublished);

        assertThat(tools.editorFactions()).containsExactly(FACTION);
        assertThat(tools.editorWorklist(FACTION, "published", "report", true, 2, 50)).isSameAs(published);
        assertThat(tools.editorWorklist(FACTION, null, " ", null, null, null)).isSameAs(unpublished);
        assertThat(catchThrowableOfType(McpToolException.class,
                () -> tools.editorWorklist(" ", null, null, null, null, null)).getViolations())
                .containsExactly("faction");
    }

    @Test
    void anArticleOutsideTheScopeAnswersLikeAMissingOne() {
        assertThat(tools.editorArticleGet(ID).variants()).hasSize(1);
        UUID other = UUID.randomUUID();
        when(articles.article(EDITOR, other)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> tools.editorArticleGet(other)).isInstanceOf(ArticleNotFoundException.class);
    }

    @Test
    void thePreviewShowsAStoredVariant() {
        ArticlePreview preview = new ArticlePreview(null, mock(ArticleDetailView.class));
        when(articles.preview(EDITOR, ID, article.variants().get("en"), null)).thenReturn(Optional.of(preview));

        assertThat(tools.editorArticlePreview(ID, null)).isSameAs(preview);
        assertThat(catchThrowableOfType(McpToolException.class, () -> tools.editorArticlePreview(ID, "de")).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
        when(articles.preview(EDITOR, ID, article.variants().get("en"), null)).thenReturn(Optional.empty());
        assertThat(catchThrowableOfType(McpToolException.class, () -> tools.editorArticlePreview(ID, "en")).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
    }

    @Test
    void theLinksAndTheChangeLog() {
        DcisLinkOption option = new DcisLinkOption(SourceKind.OPERATIVE, UUID.randomUUID(), "SYN", "https://dcis/o");
        when(articles.dcisLinks(EDITOR, "SYN", EditorArticleMcpTools.MAX_LINKS)).thenReturn(List.of(option));
        when(articles.dcisLinks(EDITOR, null, 5)).thenReturn(List.of());
        ArticleHistoryQuery.Revisions revisions = new ArticleHistoryQuery.Revisions(List.of(), 0);
        ArticleHistoryQuery.Changes changes = new ArticleHistoryQuery.Changes(true, List.of());
        when(history.revisions(EDITOR, ID, 0, 20)).thenReturn(Optional.of(revisions));
        when(history.changes(EDITOR, ID, 7L)).thenReturn(Optional.of(changes));

        assertThat(tools.editorDcisLinks("SYN", null)).containsExactly(option);
        assertThat(tools.editorDcisLinks(null, 5)).isEmpty();
        assertThat(tools.editorArticleRevisions(ID, null, null)).isSameAs(revisions);
        assertThat(tools.editorArticleChanges(ID, 7L)).isSameAs(changes);
        assertThat(catchThrowableOfType(McpToolException.class, () -> tools.editorArticleRevisions(ID, 2, null))
                .getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(catchThrowableOfType(McpToolException.class, () -> tools.editorArticleChanges(ID, 8L))
                .getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
    }
}
