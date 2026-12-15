/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.out.ArticleRepositoryPort;
import de.paladinsinn.torg.codex.domain.model.Article;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The read use cases of the file-based articles (ADR-045): sorted listing and lookups by id and slug over the
 * read-only store, and the reader view that reports each opened article.
 */
class ArticleQueryServiceTest {
    private static final Article CHANGELOG = new Article(UUID.fromString("b3a08d46-d21c-48f4-a733-db747f9051f3"),
            "changelog", "Changelog", "## Version 1.3.1");
    private static final Article CREDITS = new Article(UUID.fromString("64e12c96-cd8f-41b4-8c90-b047428f0dba"),
            "credits", "credits", "* Icons");
    private static final Article ABOUT = new Article(UUID.fromString("0f000000-0000-4000-8000-000000000001"),
            "about", "Credits", "Same title, other slug.");

    private final ArticleRepositoryPort repository = () -> List.of(CREDITS, CHANGELOG, ABOUT);
    private final ArticleQueryService service = new ArticleQueryService(repository);

    @Test
    void listsAllArticlesByTitleIgnoringCaseThenBySlug() {
        assertThat(service.findAll()).containsExactly(CHANGELOG, ABOUT, CREDITS);
    }

    @Test
    void findsAnArticleByItsStableId() {
        assertThat(service.findById(CREDITS.id())).contains(CREDITS);
        assertThat(service.findById(UUID.fromString("00000000-0000-4000-8000-000000000000"))).isEmpty();
    }

    @Test
    void findsAnArticleByItsSlug() {
        assertThat(service.findBySlug("changelog")).contains(CHANGELOG);
        assertThat(service.findBySlug("missing")).isEmpty();
    }

    @Test
    void reportsTheViewOfAnArticleThatAReaderOpens() {
        List<String> views = new ArrayList<>();
        ArticleQueryService viewing = new ArticleQueryService(repository, views::add);

        assertThat(viewing.viewBySlug("credits")).contains(CREDITS);
        assertThat(viewing.viewBySlug("missing")).isEmpty();

        assertThat(views).containsExactly("credits");
    }

    @Test
    void lookupsWithoutAReaderViewReportNothing() {
        List<String> views = new ArrayList<>();
        ArticleQueryService viewing = new ArticleQueryService(repository, views::add);

        viewing.findAll();
        viewing.findById(CREDITS.id());
        viewing.findBySlug("credits");

        assertThat(views).isEmpty();
    }

    @Test
    void withoutObserverTheReaderViewStillFindsTheArticle() {
        assertThat(service.viewBySlug("changelog")).contains(CHANGELOG);
    }
}
