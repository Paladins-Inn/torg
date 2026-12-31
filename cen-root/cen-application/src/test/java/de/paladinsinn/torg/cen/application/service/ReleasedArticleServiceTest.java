/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ReleasedArticleQuery.ReleasedArticle;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The sitemap of Core Earth News lists each released article of the faction catalogue once (ADR-069). */
class ReleasedArticleServiceTest {
    private static final Instant RELEASED = Instant.parse("2026-12-30T10:00:00Z");
    private static final Instant MODIFIED = Instant.parse("2026-12-31T10:00:00Z");

    private final ArticlePersistencePort articles = mock(ArticlePersistencePort.class);
    private final FactionCatalogue factions = new FactionCatalogue(List.of("delphi-council", "cyberpapacy"));

    private static Article article(final String faction, final ArticleState state, final Instant modified) {
        return Article.builder().id(UUID.randomUUID()).faction(faction).state(state).released(RELEASED)
                .source(new SourceRef(SourceKind.MISSION, UUID.randomUUID()))
                .modified(modified).build();
    }

    @Test
    void eachReleasedArticleOfTheCatalogueIsListedOnceWithItsLastChange() {
        Article delphi = article("delphi-council", ArticleState.RELEASED, MODIFIED);
        Article cyber = article("cyberpapacy", ArticleState.RELEASED, null);
        Article withdrawn = article("delphi-council", ArticleState.WITHDRAWN, MODIFIED);
        Article foreign = article("unknown", ArticleState.RELEASED, MODIFIED);
        when(articles.findByFactionAndState(eq("delphi-council"), eq(ArticleState.RELEASED)))
                .thenReturn(List.of(delphi, delphi, withdrawn, foreign));
        when(articles.findByFactionAndState(eq("cyberpapacy"), eq(ArticleState.RELEASED))).thenReturn(List.of(cyber));

        List<ReleasedArticle> released = new ReleasedArticleService(articles, factions).released();

        assertThat(released).containsExactly(new ReleasedArticle(delphi.id(), MODIFIED),
                new ReleasedArticle(cyber.id(), RELEASED));
        verify(articles, never()).findByFactionAndState(eq("unknown"), any());
    }

    @Test
    void theCollaboratorsAreRequired() {
        assertThatThrownBy(() -> new ReleasedArticleService(null, factions)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReleasedArticleService(articles, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReleasedArticle(null, null)).isInstanceOf(NullPointerException.class);
    }
}
