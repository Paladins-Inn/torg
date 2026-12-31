/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand.IngestionResult;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.Campaign;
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
 * The version of the declaration of a consent reaches the copy of an operative (ADR-041, ADR-065). It changes no text,
 * so the edited articles get no notice when the DCIS sends it the first time or a renewed consent.
 */
class ConsentDeclarationIngestionTest {
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final SourceRef HERO = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 0xd1));

    private InMemoryStores.Sources sources;
    private InMemoryStores.Articles articles;
    private SourceIngestionService service;

    @BeforeEach
    void setUp() {
        sources = new InMemoryStores.Sources();
        articles = new InMemoryStores.Articles();
        service = new SourceIngestionService(sources, articles, new InMemoryStores.Campaigns(),
                new InMemoryStores.Templates(), new FactionCatalogue(List.of("delphi-council", "synthetic-faction")),
                Clock.fixed(NOW, ZoneOffset.UTC), UUID::randomUUID, InMemoryStores.LINKS, event -> { });
    }

    private static SourceObject hero(final int version, final String declaration) {
        return SourceObject.builder().ref(HERO).version(version).name("SYN Hero").summary("SYN brave").newsConsent(true)
                .newsConsentDeclaration(declaration).ced(Campaign.START).cedAssigned(true)
                .factions(Set.of("synthetic-faction")).build();
    }

    @Test
    void theFirstAndARenewedDeclarationGiveNoNotice() {
        service.ingest(hero(1, null));
        Article draft = articles.articles.values().iterator().next();
        articles.save(draft.withVariant(new ArticleVariant("en", "SYN edited", "SYN", "SYN"), NOW));

        assertThat(service.ingest(hero(2, "2026-12-29"))).isEqualTo(IngestionResult.UPDATED);
        assertThat(service.ingest(hero(3, "2026-12-31"))).isEqualTo(IngestionResult.UPDATED);
        assertThat(service.ingest(hero(3, "2026-12-31"))).isEqualTo(IngestionResult.DUPLICATE);

        assertThat(articles.articles.values()).singleElement().extracting(Article::notice).isNull();
        assertThat(sources.find(HERO).orElseThrow().source().coversAiProcessing()).isTrue();
    }

    @Test
    void aChangeOfTheTextBesideTheDeclarationGivesTheNotice() {
        service.ingest(hero(1, "2026-12-29"));
        Article draft = articles.articles.values().iterator().next();
        articles.save(draft.withVariant(new ArticleVariant("en", "SYN edited", "SYN", "SYN"), NOW));

        service.ingest(hero(2, "2026-12-31").toBuilder().summary("SYN braver").build());

        assertThat(articles.articles.values()).singleElement().extracting(Article::notice)
                .isEqualTo(SourceNotice.SOURCE_CHANGED);
    }
}
