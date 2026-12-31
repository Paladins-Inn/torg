/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.out.ArticleAuthorPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleEventPort;
import de.paladinsinn.torg.cen.application.port.out.PublishedArticle;
import de.paladinsinn.torg.cen.application.port.out.EditorNames;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleAuthor;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.LinkPolicy;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.TeamMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The authors and the AI label of the articles (ADR-071): an editor who saves becomes an author with the display name of
 * the profile, a renamed profile renames its entries, a purged profile keeps its names, and the switch of the label is a
 * change of an editor. The editing page lists the team of a debrief. All data is synthetic.
 */
class ArticleAuthorsTest {
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final UUID PROFILE = new UUID(0, 0xe1);
    private static final EditorCaller NAMED = new EditorCaller(PROFILE, true, Set.of());
    private static final EditorCaller NAMELESS = new EditorCaller(new UUID(0, 0xe2), true, Set.of());
    private static final EditorCaller WITHOUT_PROFILE = new EditorCaller(null, true, Set.of());
    private static final LinkPolicy LINKS = new LinkPolicy("https://dcis.example.org", "https://codex.example.org");

    private InMemoryStores.Articles articles;
    private InMemoryStores.Sources sources;
    private ArticleEditorService service;
    private Article draft;

    @BeforeEach
    void setUp() {
        articles = new InMemoryStores.Articles();
        sources = new InMemoryStores.Sources();
        EditorNames names = profile -> PROFILE.equals(profile) ? Optional.of("SYN Editor") : Optional.empty();
        service = new ArticleEditorService(articles, sources, new FactionCatalogue(List.of("delphi-council")), LINKS,
                Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofDays(30), InMemoryStores.LINKS, event -> {
                }, names);
        draft = articles.put(Article.draft(new UUID(0, 1), "delphi-council",
                new SourceRef(SourceKind.MISSION, new UUID(0, 2)), new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
    }

    @Test
    void anEditorWithADisplayNameBecomesAnAuthor() {
        Article saved = service.saveVariant(NAMELESS, draft.id(), SeenArticle.of(draft),
                new ArticleVariant("de", "SYN", "SYN", "SYN"));
        assertThat(saved.authors()).isEmpty();
        saved = service.saveVariant(WITHOUT_PROFILE, draft.id(), SeenArticle.of(saved),
                new ArticleVariant("fr", "SYN", "SYN", "SYN"));
        assertThat(saved.authors()).isEmpty();
        saved = service.saveVariant(NAMED, draft.id(), SeenArticle.of(saved),
                new ArticleVariant("es", "SYN", "SYN", "SYN", "", true));

        assertThat(saved.authors()).containsExactly(new ArticleAuthor(PROFILE, "SYN Editor"));
        assertThat(saved.variants().get("es").aiAssisted()).isTrue();
        assertThat(ArticleDetailView.of(saved.release(NOW), "delphi-council",
                saved.readerVariant("es").orElseThrow(), null))
                .satisfies(view -> {
                    assertThat(view.aiLabel()).isTrue();
                    assertThat(view.authors()).containsExactly("SYN Editor");
                });
    }

    @Test
    void theSwitchOfTheLabelIsAChangeOfAnEditor() {
        Article hidden = service.setAiLabelHidden(NAMED, draft.id(), SeenArticle.of(draft), true);

        assertThat(hidden.aiLabelHidden()).isTrue();
        assertThat(hidden.authors()).extracting(ArticleAuthor::name).containsExactly("SYN Editor");
        assertThat(hidden.state()).isEqualTo(ArticleState.DRAFT);
        assertThat(ArticleDetailView.of(hidden, "delphi-council", hidden.variantFor("en").orElseThrow(), null)
                .aiLabel()).isFalse();
    }

    @Test
    void theNamesFollowTheProfileAndStayAfterThePurge() {
        Article inWork = articles.put(draft.withAuthor(PROFILE, "SYN Editor"));
        Article released = articles.put(Article.draft(new UUID(0, 7), "delphi-council",
                new SourceRef(SourceKind.MISSION, new UUID(0, 8)), new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW)
                .withAuthor(PROFILE, "SYN Editor").release(NOW));
        Article renamedBefore = articles.put(Article.draft(new UUID(0, 9), "delphi-council",
                new SourceRef(SourceKind.MISSION, new UUID(0, 10)), new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW)
                .withAuthor(PROFILE, "SYN New").release(NOW));
        List<String> calls = new ArrayList<>();
        List<PublishedArticle> updated = new ArrayList<>();
        ArticleAuthorService authors = new ArticleAuthorService(new ArticleAuthorPort() {
            @Override
            public List<UUID> articlesOf(final UUID profile) {
                return List.of(inWork.id(), released.id(), renamedBefore.id());
            }

            @Override
            public int release(final UUID profile) {
                calls.add("release");
                return 1;
            }
        }, articles, sources, new ArticleEventPort() {
            @Override
            public void publish(final de.paladinsinn.torg.cen.domain.event.ArticleChanged event) {
                calls.add("changed");
            }

            @Override
            public void updated(final PublishedArticle article) {
                updated.add(article);
            }
        });

        authors.profileRenamed(PROFILE, "SYN New");
        authors.profileRenamed(PROFILE, " ");
        authors.profileRenamed(PROFILE, null);
        authors.profilePurged(PROFILE);

        assertThat(articles.findById(inWork.id()).orElseThrow().authors()).extracting(ArticleAuthor::name)
                .containsExactly("SYN New");
        assertThat(articles.findById(inWork.id()).orElseThrow().version()).isEqualTo(inWork.version() + 1);
        assertThat(articles.findById(renamedBefore.id()).orElseThrow().version()).isEqualTo(renamedBefore.version());
        assertThat(updated).singleElement().satisfies(article -> {
            assertThat(article.id()).isEqualTo(released.id());
            assertThat(article.authors()).containsExactly("SYN New");
        });
        assertThat(calls).containsExactly("release");
        assertThatThrownBy(() -> authors.profileRenamed(null, "SYN")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> authors.profilePurged(null)).isInstanceOf(NullPointerException.class);
        assertThat(EditorNames.NONE.displayName(PROFILE)).isEmpty();
    }

    @Test
    void aReleasedArticleAnnouncesItsLabelAndItsAuthors() {
        List<PublishedArticle> updated = new ArrayList<>();
        ArticleEditorService announcing = new ArticleEditorService(articles, sources,
                new FactionCatalogue(List.of("delphi-council")), LINKS, Clock.fixed(NOW, ZoneOffset.UTC),
                Duration.ofDays(30), InMemoryStores.LINKS, new ArticleEventPort() {
                    @Override
                    public void publish(final de.paladinsinn.torg.cen.domain.event.ArticleChanged event) {
                        // the messages of the editors are not part of this test
                    }

                    @Override
                    public void updated(final PublishedArticle article) {
                        updated.add(article);
                    }
                }, profile -> Optional.of("SYN Editor"));
        Article released = articles.put(draft.withVariant(new ArticleVariant("de", "SYN", "SYN", "SYN", "", true), NOW)
                .release(NOW));

        Article hidden = announcing.setAiLabelHidden(NAMED, released.id(), SeenArticle.of(released), true);
        announcing.setAiLabelHidden(NAMED, released.id(), SeenArticle.of(hidden), true);

        assertThat(updated).singleElement().satisfies(article -> {
            assertThat(article.aiLabelHidden()).isTrue();
            assertThat(article.authors()).containsExactly("SYN Editor");
            assertThat(article.variants()).extracting(ArticleVariant::aiAssisted).containsExactly(true, false);
        });
        assertThat(new PublishedArticle(released.id(), 1, "delphi-council", released.source(), null, null, NOW, null,
                List.of(), List.of(), false, null).authors()).isEmpty();
    }

    @Test
    void theEditingPageListsTheTeamWithTheirConsents() {
        SourceRef debrief = new SourceRef(SourceKind.DEBRIEF, new UUID(0, 3));
        UUID allowed = new UUID(0, 0xa1);
        UUID named = new UUID(0, 0xa2);
        UUID unknown = new UUID(0, 0xa3);
        sources.save(new SourceRecord(SourceObject.builder().ref(new SourceRef(SourceKind.OPERATIVE, allowed))
                .version(1).name("SYN Allowed").newsConsent(true)
                .newsConsentDeclaration(SourceObject.AI_PROCESSING_DECLARATION).build(), NOW));
        sources.save(new SourceRecord(SourceObject.builder().ref(new SourceRef(SourceKind.OPERATIVE, named))
                .version(1).name("SYN Named").newsConsent(true).newsConsentDeclaration("2026-12-29").build(), NOW));
        sources.save(new SourceRecord(SourceObject.builder().ref(debrief).version(1).team(List.of(
                new TeamMember(allowed, "SYN debrief", "GOOD"), new TeamMember(named, null, null),
                new TeamMember(unknown, null, null))).build(), NOW));
        Article article = articles.put(Article.draft(new UUID(0, 4), "delphi-council", debrief,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));

        EditorArticleView view = service.article(NAMED, article.id()).orElseThrow();

        assertThat(view.team()).containsExactly(
                new EditorArticleView.TeamEntry("SYN Allowed", "https://dcis.example.org/operative/" + allowed,
                        "GOOD", "SYN debrief", true),
                new EditorArticleView.TeamEntry("SYN Named", "https://dcis.example.org/operative/" + named, null, null,
                        false),
                new EditorArticleView.TeamEntry(null, "https://dcis.example.org/operative/" + unknown, null, null,
                        false));
        sources.save(new SourceRecord(SourceObject.builder().ref(draft.source()).version(1).build(), NOW));
        assertThat(service.article(NAMED, draft.id()).orElseThrow().team()).isEmpty();
        Article gone = articles.put(Article.draft(new UUID(0, 5), "delphi-council",
                new SourceRef(SourceKind.MISSION, new UUID(0, 6)), new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
        assertThat(service.article(NAMED, gone.id()).orElseThrow().team()).isEmpty();
        assertThat(new EditorArticleView(article, null, "x", null).team()).isEmpty();
        assertThat(new EditorArticleView(article, null, "x").team()).isEmpty();
        assertThat(new ArticleDetailView(article.id(), "delphi-council", "delphi-council", SourceKind.DEBRIEF, "en",
                false, List.of("en"), "SYN", "SYN", "SYN", null, "", List.of(), null, null, NOW))
                .satisfies(detail -> {
                    assertThat(detail.aiLabel()).isFalse();
                    assertThat(detail.authors()).isEmpty();
                });
        assertThat(new ArticleDetailView(article.id(), "delphi-council", "delphi-council", SourceKind.DEBRIEF, "en",
                false, List.of("en"), "SYN", "SYN", "SYN", null, "", List.of(), null, null, NOW, false, null)
                .authors()).isEmpty();
    }
}
