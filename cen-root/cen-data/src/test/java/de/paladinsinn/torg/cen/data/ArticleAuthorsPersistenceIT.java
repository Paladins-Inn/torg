/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data;

import de.paladinsinn.torg.cen.application.port.out.ArticleAuthorPort;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleAuthor;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The AI provenance and the authors of the articles against PostgreSQL (ADR-071): they round-trip, a profile
 * finds its articles, and a purged profile keeps its names without the reference. The data is generated in the test.
 */
@SpringBootTest(classes = {CenDataTestApplication.class, CenPersistenceIT.Containers.class})
@ActiveProfiles("test")
class ArticleAuthorsPersistenceIT {
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final UUID EDITOR = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    @Autowired
    private ArticlePersistencePort articles;

    @Autowired
    private ArticleAuthorPort authors;

    @Autowired
    private SourcePersistencePort sources;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanUp() {
        jdbc.update("DELETE FROM cen_article");
        jdbc.update("DELETE FROM cen_source");
    }

    @Test
    void theProvenanceAndTheAuthorsRoundTripAndKeepTheirNames() {
        SourceRef mission = new SourceRef(SourceKind.MISSION, UUID.randomUUID());
        sources.save(new SourceRecord(SourceObject.builder().ref(mission).version(1).name("SYN Mission").build(), NOW));
        Article draft = Article.draft(UUID.randomUUID(), "synthetic", mission,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW);
        Article saved = articles.save(draft.withVariant(new ArticleVariant("de", "SYN", "SYN", "SYN", "", true), NOW)
                .withAiLabelHidden(true).withAuthor(EDITOR, "SYN Editor").withAuthor(OTHER, "SYN Other"));

        Article stored = articles.findById(saved.id()).orElseThrow();
        assertThat(stored.variants().get("de").aiAssisted()).isTrue();
        assertThat(stored.variants().get("en").aiAssisted()).isFalse();
        assertThat(stored.aiLabelHidden()).isTrue();
        assertThat(stored.authors()).containsExactly(new ArticleAuthor(EDITOR, "SYN Editor"),
                new ArticleAuthor(OTHER, "SYN Other"));

        assertThat(authors.articlesOf(EDITOR)).containsExactly(saved.id());
        assertThat(authors.articlesOf(UUID.randomUUID())).isEmpty();
        assertThat(authors.release(OTHER)).isEqualTo(1);
        assertThat(authors.release(UUID.randomUUID())).isZero();

        assertThat(articles.findById(saved.id()).orElseThrow().authors()).containsExactly(
                new ArticleAuthor(EDITOR, "SYN Editor"), new ArticleAuthor(null, "SYN Other"));
    }
}
