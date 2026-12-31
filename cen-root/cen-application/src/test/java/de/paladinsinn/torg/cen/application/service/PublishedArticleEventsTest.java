/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.out.ArticleDeletionEventPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleEventPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleKey;
import de.paladinsinn.torg.cen.application.port.out.PublishedArticle;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.LinkPolicy;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged;
import de.paladinsinn.torg.cen.domain.event.ArticlesDeleted;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * The announcements of the released articles to other systems (ADR-065): a release, a change that a reader sees, a
 * withdrawal, and a deletion of an article that was released, whether an editor or an event of the DCIS causes them.
 * Drafts announce nothing.
 */
class PublishedArticleEventsTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final LocalDate CED = LocalDate.of(2018, 3, 5);
    private static final FactionCatalogue FACTIONS = new FactionCatalogue(List.of("delphi-council",
            "synthetic-faction"));
    private static final EditorCaller EDITOR = new EditorCaller(UUID.randomUUID(), false, Set.of("synthetic-faction"));
    private static final SourceRef MISSION = new SourceRef(SourceKind.MISSION, new UUID(0, 1));
    private static final ArticleVariant EN = new ArticleVariant("en", "SYN Title", "SYN teaser", "SYN text");

    /** Records every call of both ports. */
    private final List<Object> announced = new ArrayList<>();
    private final Recorder recorder = new Recorder();
    private InMemoryStores.Articles articles;
    private InMemoryStores.Sources sources;
    private ArticleEditorService editor;
    private SourceIngestionService ingestion;
    private ArticleDeletionService deletion;

    @BeforeEach
    void setUp() {
        articles = new InMemoryStores.Articles();
        sources = new InMemoryStores.Sources();
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        editor = new ArticleEditorService(articles, sources, FACTIONS,
                new LinkPolicy("https://dcis.example.org", "https://codex.example.org"), clock, Duration.ofDays(30),
                InMemoryStores.LINKS, recorder);
        ingestion = new SourceIngestionService(sources, articles, new InMemoryStores.Campaigns(),
                new InMemoryStores.Templates(), FACTIONS, clock, UUID::randomUUID, InMemoryStores.LINKS, recorder);
        deletion = new ArticleDeletionService(articles, recorder);
    }

    private static SourceObject mission(final int version, final LocalDate ced, final String summary) {
        return SourceObject.builder().ref(MISSION).version(version).name("SYN Mission").summary(summary).ced(ced)
                .happened(NOW.minusSeconds(3600)).factions(Set.of("synthetic-faction")).build();
    }

    private Article draft() {
        sources.save(new SourceRecord(mission(1, CED, "SYN summary"), NOW));
        return articles.put(Article.draft(UUID.randomUUID(), "synthetic-faction", MISSION, EN, NOW));
    }

    private SeenArticle seen(final UUID article) {
        return articles.findById(article).map(SeenArticle::of).orElseThrow();
    }

    private List<Object> without(final Class<?> type) {
        return announced.stream().filter(call -> !type.isInstance(call)).toList();
    }

    @Test
    void aReleaseAnnouncesTheCompleteVariantsAndTheDatesOfTheSource() {
        Article draft = draft();
        editor.saveVariant(EDITOR, draft.id(), seen(draft.id()), new ArticleVariant("de", "SYN Titel", "", ""));
        assertThat(without(ArticleChanged.class)).isEmpty();

        Article released = editor.release(EDITOR, draft.id(), seen(draft.id()));

        assertThat(without(ArticleChanged.class)).singleElement().isEqualTo(new Released(new PublishedArticle(
                draft.id(), released.version(), "synthetic-faction", MISSION, CED, NOW.minusSeconds(3600), NOW, null,
                List.of(), List.of(EN))));
    }

    @Test
    void aChangeOfAReleasedArticleIsAnnouncedOnlyIfAReaderSeesIt() {
        Article draft = draft();
        editor.release(EDITOR, draft.id(), seen(draft.id()));
        announced.clear();

        editor.saveVariant(EDITOR, draft.id(), seen(draft.id()), new ArticleVariant("fr", "SYN Titre", "", ""));
        articles.put(articles.findById(draft.id()).orElseThrow().noticed(SourceNotice.SOURCE_CHANGED, NOW));
        editor.acknowledgeNotice(EDITOR, draft.id(), seen(draft.id()));
        assertThat(without(ArticleChanged.class)).isEmpty();

        ArticleVariant german = new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text");
        Article changed = editor.saveVariant(EDITOR, draft.id(), seen(draft.id()), german);

        assertThat(without(ArticleChanged.class)).singleElement().isInstanceOfSatisfying(Updated.class, updated -> {
            assertThat(updated.article().version()).isEqualTo(changed.version());
            assertThat(updated.article().variants()).containsExactly(german, EN);
        });
    }

    @Test
    void aWithdrawalAndTheDeletionOfAnArticleThatWasReleasedAreAnnouncedWithItsIdentifiers() {
        Article draft = draft();
        editor.release(EDITOR, draft.id(), seen(draft.id()));
        announced.clear();

        Article withdrawn = editor.withdraw(EDITOR, draft.id());
        Article edited = editor.saveVariant(EDITOR, draft.id(), seen(draft.id()), EN);
        deletion.delete(EDITOR, Map.of(draft.id(), SeenArticle.of(edited)));

        assertThat(without(ArticleChanged.class)).containsExactly(
                new Withdrawn(new ArticleKey(draft.id(), withdrawn.version(), "synthetic-faction", MISSION)),
                new ArticlesDeleted(1),
                new Deleted(new ArticleKey(draft.id(), edited.version(), "synthetic-faction", MISSION)));
    }

    @Test
    void theDeletionOfADraftAnnouncesNothing() {
        Article draft = draft();
        Article inEdit = articles.put(Article.draft(UUID.randomUUID(), "synthetic-faction", MISSION, EN, NOW)
                .toBuilder().state(ArticleState.IN_EDIT).edited(true).build());

        deletion.delete(EDITOR, Map.of(draft.id(), SeenArticle.of(draft), inEdit.id(), SeenArticle.of(inEdit)));

        assertThat(announced).containsExactly(new ArticlesDeleted(2));
    }

    @Test
    void aSourceEventThatChangesTheDatesOfAReleasedArticleAnnouncesItWithItsStoredVersion() {
        Article draft = draft();
        editor.release(EDITOR, draft.id(), seen(draft.id()));
        announced.clear();

        ingestion.ingest(mission(2, CED, "SYN summary changed"));
        assertThat(announced).isEmpty();

        ingestion.ingest(mission(3, CED.plusDays(1), "SYN summary changed"));

        Article stored = articles.findById(draft.id()).orElseThrow();
        assertThat(announced).singleElement().isInstanceOfSatisfying(Updated.class, updated -> {
            assertThat(updated.article().ced()).isEqualTo(CED.plusDays(1));
            assertThat(updated.article().version()).isEqualTo(stored.version());
        });
    }

    @Test
    void theFirstCopyOfASourceAnnouncesTheReleasedArticlesThatHadNone() {
        Article released = articles.put(Article.draft(UUID.randomUUID(), "synthetic-faction", MISSION, EN, NOW)
                .release(NOW));

        ingestion.ingest(mission(1, CED, "SYN summary"));

        assertThat(announced).singleElement().isEqualTo(new Updated(PublishedArticle.of(released,
                mission(1, CED, "SYN summary"))));
    }

    @Test
    void aNewSourceWithoutReleasedArticlesAnnouncesNothing() {
        ingestion.ingest(mission(1, CED, "SYN summary"));

        assertThat(articles.articles).hasSize(1);
        assertThat(announced).isEmpty();
    }

    @Test
    void anArticleWithoutACopyOfItsSourceHasNoDates() {
        Article article = Article.draft(UUID.randomUUID(), "synthetic-faction", MISSION, EN, NOW).release(NOW);

        PublishedArticle published = PublishedArticle.of(article, null);

        assertThat(published.ced()).isNull();
        assertThat(published.happened()).isNull();
        assertThat(published.sameContent(new PublishedArticle(published.id(), 7, published.faction(),
                published.source(), null, null, published.released(), null, List.of(), List.of(EN)))).isTrue();
        assertThat(published.sameContent(PublishedArticle.of(article, mission(1, CED, "SYN")))).isFalse();
    }

    @Test
    void thePortsThatOnlyServeTheMessagesAnnounceNothing() {
        ArticleEventPort messages = event -> announced.add(event);
        ArticleDeletionEventPort deletions = event -> announced.add(event);
        Article article = Article.draft(UUID.randomUUID(), "synthetic-faction", MISSION, EN, NOW).release(NOW);
        PublishedArticle published = PublishedArticle.of(article, null);

        assertThatCode(() -> {
            messages.released(published);
            messages.updated(published);
            messages.withdrawn(ArticleKey.of(article));
            deletions.deleted(ArticleKey.of(article));
        }).doesNotThrowAnyException();
        assertThat(announced).isEmpty();
    }

    private record Released(PublishedArticle article) {
    }

    private record Updated(PublishedArticle article) {
    }

    private record Withdrawn(ArticleKey article) {
    }

    private record Deleted(ArticleKey article) {
    }

    /** Both ports at once, like the adapter of the application. */
    private final class Recorder implements ArticleEventPort, ArticleDeletionEventPort {
        @Override
        public void publish(final ArticleChanged event) {
            announced.add(event);
        }

        @Override
        public void publish(final ArticlesDeleted event) {
            announced.add(event);
        }

        @Override
        public void released(final PublishedArticle article) {
            announced.add(new Released(article));
        }

        @Override
        public void updated(final PublishedArticle article) {
            announced.add(new Updated(article));
        }

        @Override
        public void withdrawn(final ArticleKey article) {
            announced.add(new Withdrawn(article));
        }

        @Override
        public void deleted(final ArticleKey article) {
            announced.add(new Deleted(article));
        }
    }
}
