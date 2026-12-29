/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticlePreview;
import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleSummary;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.LinkPolicy;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The use cases behind the editing page (ADR-065): saving the form in one step, the preview that equals the pages of the
 * readers, and the dates and languages of the work list.
 */
class ArticleEditingPageTest {
    private static final SeenArticle DRAFT = new SeenArticle(ArticleState.DRAFT, null);
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final Instant HAPPENED = NOW.minusSeconds(3600);
    private static final LocalDate CED = LocalDate.of(2018, 3, 5);
    private static final String FACTION = "synthetic-faction";
    private static final FactionCatalogue FACTIONS = new FactionCatalogue(List.of("delphi-council", FACTION));
    private static final EditorCaller EDITOR = new EditorCaller(UUID.randomUUID(), false, Set.of(FACTION));
    private static final EditorCaller FOREIGN = new EditorCaller(null, false, Set.of("delphi-council"));
    private static final ArticleVariant EN = new ArticleVariant("en", "SYN Title", "SYN teaser", "SYN text");
    private static final ArticleVariant DE = new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text", "SYN Bild");
    private static final UUID IMAGE = new UUID(0, 7);

    private InMemoryStores.Articles articles;
    private InMemoryStores.Sources sources;
    private ArticleEditorService service;
    private Article draft;

    /** What a page that is opened now shows about the article. */
    private SeenArticle seen(final UUID article) {
        return articles.findById(article).map(SeenArticle::of).orElse(DRAFT);
    }

    @BeforeEach
    void setUp() {
        articles = new InMemoryStores.Articles();
        sources = new InMemoryStores.Sources();
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new ArticleEditorService(articles, sources, FACTIONS,
                new LinkPolicy("https://dcis.example.org", "https://codex.example.org"), clock, Duration.ofDays(30), InMemoryStores.LINKS,
                event -> { });
        SourceRef ref = new SourceRef(SourceKind.MISSION, new UUID(0, 1));
        sources.save(new SourceRecord(SourceObject.builder().ref(ref).version(1).name("SYN Mission")
                .happened(HAPPENED).ced(CED).build(), NOW));
        draft = articles.put(Article.draft(UUID.randomUUID(), FACTION, ref, EN, NOW));
    }

    @Test
    void theFormIsSavedInOneStepOrNotAtAll() {
        service.attachImage(EDITOR, draft.id(), seen(draft.id()), IMAGE);

        Article saved = service.saveContent(EDITOR, draft.id(), seen(draft.id()), DE, IMAGE);

        assertThat(saved.version()).isEqualTo(2);
        assertThat(saved.titleImage()).isEqualTo(IMAGE);
        assertThat(saved.sortedVariants()).containsExactly(DE, EN);
        UUID unknown = UUID.randomUUID();
        assertThatThrownBy(() -> service.saveContent(EDITOR, draft.id(), seen(draft.id()), EN, unknown))
                .isInstanceOf(ArticleRuleException.class);
        assertThatThrownBy(() -> service.saveContent(EDITOR, draft.id(), new SeenArticle(ArticleState.RELEASED, null), EN, null))
                .isInstanceOf(ConcurrentArticleChangeException.class);
        assertThat(articles.findById(draft.id())).contains(saved);
    }

    @Test
    void thePreviewShowsTheUnsavedFormAndEqualsThePagesOfTheReadersAfterTheRelease() {
        Article withImage = service.attachImage(EDITOR, draft.id(), seen(draft.id()), IMAGE);

        ArticlePreview preview = service.preview(EDITOR, draft.id(), DE, IMAGE).orElseThrow();

        assertThat(articles.findById(draft.id())).contains(withImage);
        service.saveContent(EDITOR, draft.id(), seen(draft.id()), DE, IMAGE);
        service.release(EDITOR, draft.id(), seen(draft.id()));
        NewsQueryService news = new NewsQueryService(articles, sources, new InMemoryStores.Campaigns(), FACTIONS,
                Clock.fixed(NOW, ZoneOffset.UTC), 5, new Random(1));
        assertThat(preview.detail()).isEqualTo(news.article(draft.id(), null, "de").orElseThrow());
        assertThat(preview.teaser()).isEqualTo(news.mainPage(FACTION, "de").orElseThrow().lead());
        assertThat(preview.teaser().titleImageAlt()).isEqualTo("SYN Bild");
    }

    @Test
    void thePreviewKeepsTheReleaseTimeAndNeedsTheScope() {
        Article released = articles.put(Article.draft(UUID.randomUUID(), FACTION,
                new SourceRef(SourceKind.REPORT, new UUID(0, 9)), EN, NOW).release(NOW.minusSeconds(60)));

        ArticlePreview preview = service.preview(EDITOR, released.id(), EN, IMAGE).orElseThrow();

        assertThat(preview.detail().released()).isEqualTo(released.released());
        assertThat(preview.detail().happened()).isNull();
        assertThat(preview.detail().titleImage()).isNull();
        assertThat(service.preview(FOREIGN, released.id(), EN, null)).isEmpty();
    }

    @Test
    void theWorkListHasTheDatesAndTheLanguages() {
        Article orphan = articles.put(Article.draft(UUID.randomUUID(), FACTION,
                new SourceRef(SourceKind.DECISION_POINT, new UUID(0, 9)), DE, NOW.minusSeconds(5)));

        assertThat(service.articles(EDITOR, new ArticleFilter(FACTION, null, null, false), 1, 25).articles()).satisfiesExactly(
                first -> {
                    assertThat(first.id()).isEqualTo(draft.id());
                    assertThat(first.happened()).isEqualTo(HAPPENED);
                    assertThat(first.ced()).isEqualTo(CED);
                    assertThat(first.expires()).isEqualTo(NOW.plus(Duration.ofDays(30)));
                    assertThat(first.languages()).containsExactly("en");
                    assertThat(first.state()).isEqualTo(ArticleState.DRAFT);
                },
                second -> assertThat(second).extracting(EditorArticleSummary::id, EditorArticleSummary::happened,
                        EditorArticleSummary::expires).containsExactly(orphan.id(), null, null));
    }

    @Test
    void anIncompleteTranslationStaysHiddenFromReaders() {
        service.release(EDITOR, draft.id(), seen(draft.id()));
        service.saveContent(EDITOR, draft.id(), seen(draft.id()), new ArticleVariant("fr", "SYN Titre", "", ""), null);
        NewsQueryService news = new NewsQueryService(articles, sources, new InMemoryStores.Campaigns(), FACTIONS,
                Clock.fixed(NOW, ZoneOffset.UTC), 5, new Random(1));

        assertThat(news.article(draft.id(), null, "fr").orElseThrow()).satisfies(view -> {
            assertThat(view.language()).isEqualTo("en");
            assertThat(view.fallbackLanguage()).isTrue();
            assertThat(view.languages()).containsExactly("en");
        });
    }
}
