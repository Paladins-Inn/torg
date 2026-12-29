/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleDeletion;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.event.ArticlesDeleted;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The deletion of whole articles (ADR-065): the scope, the shown state and notice, the images, and the one event. */
class ArticleDeletionServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final EditorCaller EDITOR = new EditorCaller(null, false, Set.of("synthetic-faction"));

    private final List<ArticlesDeleted> events = new ArrayList<>();
    private final InMemoryStores.Articles articles = new InMemoryStores.Articles();
    private final ArticleDeletionService service = new ArticleDeletionService(articles, events::add);

    private Article article(final ArticleState state, final UUID... images) {
        return articles.put(Article.draft(UUID.randomUUID(), "synthetic-faction",
                new SourceRef(SourceKind.MISSION, UUID.randomUUID()), new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW)
                .toBuilder().state(state).images(List.of(images)).build());
    }

    @ParameterizedTest
    @EnumSource(ArticleState.class)
    void anEditorDeletesAnArticleInEveryState(final ArticleState state) {
        UUID image = UUID.randomUUID();
        Article article = article(state, image);

        ArticleDeletion done = service.delete(EDITOR, Map.of(article.id(), SeenArticle.of(article)));

        assertThat(done).isEqualTo(new ArticleDeletion(List.of(article.id()), List.of(), List.of(image)));
        assertThat(articles.articles).isEmpty();
        assertThat(events).containsExactly(new ArticlesDeleted(1));
    }

    @Test
    void onlyTheArticlesThatThePageShowedAreDeletedWithOneEvent() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        Article draft = article(ArticleState.DRAFT, first, second);
        Article released = article(ArticleState.RELEASED);
        Article withdrawn = article(ArticleState.WITHDRAWN, UUID.randomUUID());
        Article noticed = articles.put(article(ArticleState.IN_EDIT).noticed(SourceNotice.SOURCE_CHANGED, NOW));
        Article foreign = articles.put(article(ArticleState.DRAFT).toBuilder().faction("other-faction").build());
        UUID missing = UUID.randomUUID();

        ArticleDeletion done = service.delete(EDITOR, Map.of(
                draft.id(), SeenArticle.of(draft), released.id(), SeenArticle.of(released),
                withdrawn.id(), new SeenArticle(ArticleState.RELEASED, null),
                noticed.id(), new SeenArticle(ArticleState.IN_EDIT, null),
                foreign.id(), SeenArticle.of(foreign), missing, new SeenArticle(ArticleState.DRAFT, null)));

        assertThat(done.deleted()).containsExactlyInAnyOrder(draft.id(), released.id());
        assertThat(done.skipped()).containsExactlyInAnyOrder(withdrawn.id(), noticed.id(), foreign.id(), missing);
        assertThat(done.images()).containsExactly(first, second);
        assertThat(articles.articles.values()).containsExactlyInAnyOrder(withdrawn, noticed, foreign);
        assertThat(events).containsExactly(new ArticlesDeleted(2));
    }

    /** Another transaction changed the article after this one read it. */
    @Test
    void anArticleThatChangesAtTheSameMomentStaysWithoutAnEvent() {
        Article article = article(ArticleState.DRAFT);
        InMemoryStores.Articles racing = new InMemoryStores.Articles() {
            @Override
            public boolean delete(final UUID id, final int version) {
                return false;
            }
        };
        racing.put(article);

        ArticleDeletion done = new ArticleDeletionService(racing, events::add)
                .delete(EDITOR, Map.of(article.id(), SeenArticle.of(article)));

        assertThat(done.skipped()).containsExactly(article.id());
        assertThat(done.images()).isEmpty();
        assertThat(events).isEmpty();
    }
}
