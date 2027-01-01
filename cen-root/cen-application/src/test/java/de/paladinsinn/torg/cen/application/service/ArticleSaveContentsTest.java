/*
 * Copyright (c) 2027 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.LinkPolicy;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged.Change;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The editor saves several language versions of an article with one click (ADR-071). All data is synthetic. */
class ArticleSaveContentsTest {
    private static final Instant NOW = Instant.parse("2027-01-01T12:00:00Z");
    private static final EditorCaller EDITOR = new EditorCaller(new UUID(0, 0xe1), false, Set.of("synthetic-faction"));
    private static final SeenArticle DRAFT = new SeenArticle(ArticleState.DRAFT, null);
    private static final ArticleVariant GERMAN = new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text", "",
            true);
    private static final ArticleVariant FRENCH = new ArticleVariant("fr", "SYN titre", "", "");

    private final List<ArticleChanged> events = new ArrayList<>();
    private InMemoryStores.Articles articles;
    private ArticleEditorService service;
    private UUID id;

    @BeforeEach
    void setUp() {
        articles = new InMemoryStores.Articles();
        service = new ArticleEditorService(articles, new InMemoryStores.Sources(),
                new FactionCatalogue(List.of("delphi-council", "synthetic-faction")),
                new LinkPolicy("https://dcis.example.org", "https://codex.example.org"),
                Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofDays(30), InMemoryStores.LINKS, events::add);
        id = articles.put(Article.draft(new UUID(0, 0x10), "synthetic-faction",
                new SourceRef(SourceKind.MISSION, new UUID(0, 1)),
                new ArticleVariant("en", "SYN title", "SYN teaser", "SYN text"), NOW.minusSeconds(60))).id();
    }

    @Test
    void severalLanguagesAreSavedAsOneChange() {
        Article saved = service.saveContents(EDITOR, id, DRAFT, List.of(GERMAN, FRENCH), null);

        assertThat(saved.variants().get("de")).isEqualTo(GERMAN);
        assertThat(saved.variants().get("fr")).isEqualTo(FRENCH);
        assertThat(saved.version()).isEqualTo(1);
        assertThat(events).extracting(ArticleChanged::change).containsExactly(Change.SAVED);
    }

    @Test
    void theTitleImageAloneCanBeSaved() {
        UUID image = new UUID(0, 5);
        service.attachImage(EDITOR, id, DRAFT, image);
        events.clear();

        Article saved = service.saveContents(EDITOR, id, new SeenArticle(ArticleState.IN_EDIT, null), List.of(),
                image);

        assertThat(saved.titleImage()).isEqualTo(image);
        assertThat(events).hasSize(1);
    }

    @Test
    void aPageThatShowedAnotherStateSavesNothing() {
        assertThatThrownBy(() -> service.saveContents(EDITOR, id, new SeenArticle(ArticleState.RELEASED, null),
                List.of(GERMAN), null)).isInstanceOf(ConcurrentArticleChangeException.class);
        assertThat(articles.findById(id).orElseThrow().variants()).containsOnlyKeys("en");
    }
}
