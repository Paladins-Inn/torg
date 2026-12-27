/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand.IngestionResult;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ingestion of the DCIS events into source copies and drafts (ADR-065): drafts per faction, the fan-out of decision
 * points, idempotency, updates of unedited drafts, and notices for edited and released articles.
 */
class SourceIngestionServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final FactionCatalogue FACTIONS = new FactionCatalogue(
            List.of("delphi-council", "synthetic-faction", "other-faction"));

    private InMemoryStores.Sources sources;
    private InMemoryStores.Articles articles;
    private SourceIngestionService service;

    @BeforeEach
    void setUp() {
        sources = new InMemoryStores.Sources();
        articles = new InMemoryStores.Articles();
        service = new SourceIngestionService(sources, articles, new InMemoryStores.Templates(), FACTIONS,
                Clock.fixed(NOW, ZoneOffset.UTC), UUID::randomUUID);
    }

    private static SourceObject mission(final int version) {
        return SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, new UUID(0, 1))).version(version)
                .name("SYN Mission").summary("SYN description v" + version)
                .factions(Set.of("synthetic-faction", "unknown-faction")).build();
    }

    @Test
    void theFirstEventCreatesTheSourceAndADraftForEachListedFaction() {
        assertThat(service.ingest(mission(1))).isEqualTo(IngestionResult.CREATED);

        assertThat(sources.records).hasSize(1);
        assertThat(sources.records.values().iterator().next().received()).isEqualTo(NOW);
        assertThat(articles.articles.values()).singleElement().satisfies(article -> {
            assertThat(article.faction()).isEqualTo("synthetic-faction");
            assertThat(article.state()).isEqualTo(ArticleState.DRAFT);
            assertThat(article.variantFor("en")).get().extracting(resolved -> resolved.variant().title())
                    .isEqualTo("SYN Mission");
        });
    }

    @Test
    void aDecisionPointCreatesADraftForEveryFaction() {
        SourceObject point = SourceObject.builder().ref(new SourceRef(SourceKind.DECISION_POINT, new UUID(0, 2)))
                .version(0).name("SYN Point").factions(Set.of("synthetic-faction")).build();

        service.ingest(point);

        assertThat(articles.articles.values()).extracting(Article::faction)
                .containsExactly("delphi-council", "synthetic-faction", "other-faction");
    }

    @Test
    void aDeletedObjectCreatesNoDraft() {
        assertThat(service.ingest(mission(1).toBuilder().deleted(NOW).build())).isEqualTo(IngestionResult.CREATED);

        assertThat(sources.records).hasSize(1);
        assertThat(articles.articles).isEmpty();
    }

    @Test
    void repeatedAndStaleEventsChangeNothing() {
        service.ingest(mission(2));
        Article draft = articles.articles.values().iterator().next();

        assertThat(service.ingest(mission(2))).isEqualTo(IngestionResult.DUPLICATE);
        assertThat(service.ingest(mission(1))).isEqualTo(IngestionResult.STALE);

        assertThat(articles.articles.values()).containsExactly(draft);
        assertThat(sources.records.values().iterator().next().source()).isEqualTo(mission(2));
    }

    @Test
    void aChangeRegeneratesUneditedDraftsAndNoticesTheOthers() {
        service.ingest(SourceObject.builder().ref(new SourceRef(SourceKind.DECISION_POINT, new UUID(0, 3)))
                .version(1).name("SYN Point").summary("SYN summary").build());
        List<Article> drafts = List.copyOf(articles.articles.values());
        articles.save(drafts.get(1).withVariant(new ArticleVariant("de", "SYN", "SYN", "SYN"), NOW));
        articles.save(drafts.get(2).release(NOW));

        assertThat(service.ingest(SourceObject.builder().ref(drafts.getFirst().source()).version(2)
                .name("SYN Point renamed").summary("SYN summary").build())).isEqualTo(IngestionResult.UPDATED);

        List<Article> after = List.copyOf(articles.articles.values());
        assertThat(after.get(0).notice()).isNull();
        assertThat(after.get(0).variantFor("en")).get().extracting(resolved -> resolved.variant().title())
                .isEqualTo("SYN Point renamed");
        assertThat(after.get(1).notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
        assertThat(after.get(1).variantFor("en")).get().extracting(resolved -> resolved.variant().title())
                .isEqualTo("SYN Point");
        assertThat(after.get(2).notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
        assertThat(after.get(2).state()).isEqualTo(ArticleState.RELEASED);
    }

    @Test
    void aDeletionNoticesEveryArticleAndWithdrawsNothing() {
        service.ingest(mission(1));
        Article draft = articles.articles.values().iterator().next();
        articles.save(draft.release(NOW));

        assertThat(service.ingest(mission(2).toBuilder().deleted(NOW).build())).isEqualTo(IngestionResult.UPDATED);

        assertThat(articles.articles.values()).singleElement().satisfies(article -> {
            assertThat(article.notice()).isEqualTo(SourceNotice.SOURCE_DELETED);
            assertThat(article.state()).isEqualTo(ArticleState.RELEASED);
        });
    }
}
