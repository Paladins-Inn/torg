/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * The history of an article for every kind of user (ADR-065, ADR-066): only an editor of the faction reads former texts, no
 * public page and no log carries one, the end of a consent keeps them, and a pseudonymisation erases them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class EditorHistoryIT {
    private static final SeenArticle DRAFT = new SeenArticle(ArticleState.DRAFT, null);
    private static final String FORMER = "SYN-ED former wording";
    private static final String LATER = "SYN-ED later wording";
    private static final EditorCaller EDITOR = new EditorCaller(null, false, Set.of(EditorNewsData.FACTION));

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private ArticleEditorCommand editor;
    @Autowired
    private SourceEventCommand events;
    @Autowired
    private JdbcTemplate jdbc;

    private EditorNewsData data;
    private MockMvc mvc;

    /** The events create articles with ids of their own. */
    private void removeArticles() {
        jdbc.update("DELETE FROM cen_article WHERE source_id::text LIKE ?", EditorNewsData.ID_PREFIX + "%");
        EditorNewsData.remove(jdbc);
    }

    /** What a page that is opened now shows about the article. */
    private SeenArticle seen(final UUID article) {
        return articles.findById(article).map(SeenArticle::of).orElse(DRAFT);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        removeArticles();
        EditorNewsData.profile(jdbc);
        data = new EditorNewsData(sources, articles);
    }

    @AfterEach
    void tearDown() {
        removeArticles();
    }

    private static RequestPostProcessor role(final String role) {
        return user("syn-user").authorities(new SimpleGrantedAuthority(role),
                new UserProfileAuthority(EditorNewsData.EDITOR_PROFILE));
    }

    private Article edited(final SourceKind kind) {
        Article draft = data.draft(kind, "SYN-ED Subject");
        Article first = editor.saveVariant(EDITOR, draft.id(), seen(draft.id()), new ArticleVariant("en", "SYN-ED Subject", "SYN", FORMER));
        return editor.saveVariant(EDITOR, draft.id(), seen(draft.id()),
                new ArticleVariant("en", "SYN-ED Subject", "SYN", LATER));
    }

    private String answer(final String path, final RequestPostProcessor who, final int status) throws Exception {
        var response = mvc.perform(get(path).with(who).header("Accept-Language", "en-GB")).andReturn().getResponse();
        assertThat(response.getStatus()).as(path).isEqualTo(status);
        return response.getContentAsString();
    }

    private static String path(final Article article) {
        return "/editor/articles/" + article.id() + "/history";
    }

    private long latest(final Article article) {
        return jdbc.queryForObject("SELECT max(rev) FROM cen_article_aud WHERE id = ?", Long.class, article.id());
    }

    private int former(final String text) {
        return jdbc.queryForObject("SELECT count(*) FROM cen_article_variant_aud WHERE concat(title, teaser, text) LIKE ?",
                Integer.class, "%" + text + "%");
    }

    @Test
    void onlyAnEditorOfTheFactionReadsTheFormerTexts(final CapturedOutput output) throws Exception {
        Article article = edited(SourceKind.MISSION);
        String changes = path(article) + "/" + latest(article) + "/changes";

        for (String role : List.of("ROLE_EDITOR", "ROLE_EDITOR_synthetic-faction")) {
            assertThat(answer(path(article), role(role), 200)).contains(changes).contains("Changed")
                    .doesNotContain(FORMER, LATER);
            assertThat(answer(path(article) + "?page=0", role(role), 200)).contains(changes);
            assertThat(answer(changes, role(role), 200)).contains("Article text (", FORMER, LATER)
                    .doesNotContain("ersion", "SYN-ED Subject");
        }
        for (String path : List.of(path(article), changes)) {
            assertThat(answer(path, role("ROLE_EDITOR_other-faction"), 404)).doesNotContain(FORMER, LATER);
            assertThat(answer(path, role("ROLE_ADMIN"), 403)).doesNotContain(FORMER, LATER);
            assertThat(answer(path, role("ROLE_USER"), 403)).doesNotContain(FORMER, LATER);
            assertThat(answer(path, anonymous(), 403)).doesNotContain(FORMER, LATER);
        }
        assertThat(answer(path(article) + "/" + Long.MAX_VALUE + "/changes", role("ROLE_EDITOR"), 404)).isNotNull();
        assertThat(answer("/editor/articles/" + UUID.randomUUID() + "/history", role("ROLE_EDITOR"), 404)).isNotNull();

        editor.release(EDITOR, article.id(), seen(article.id()));
        assertThat(answer("/news/" + article.id(), anonymous(), 200)).contains(LATER).doesNotContain(FORMER);
        assertThat(output).doesNotContain(FORMER);
    }

    @Test
    void theEditingPageOffersTheHistory() throws Exception {
        Article article = edited(SourceKind.MISSION);

        assertThat(answer("/editor/articles/" + article.id(), role("ROLE_EDITOR"), 200))
                .contains("id=\"cen-history\"", "hx-get=\"" + path(article) + "\"");
    }

    @Test
    void theEndOfAConsentKeepsTheFormerTextsAndAPseudonymisationErasesThem() throws Exception {
        SourceObject hero = data.source(SourceKind.OPERATIVE, "SYN-ED Erased Hero").toBuilder().newsConsent(true).build();
        events.ingest(hero.toBuilder().version(2).build());
        Article about = articles.findBySource(hero.ref()).getFirst();
        about = editor.saveVariant(EDITOR, about.id(), seen(about.id()), new ArticleVariant("en", "SYN-ED Erased Hero", "SYN", FORMER));
        about = editor.saveVariant(EDITOR, about.id(), seen(about.id()), new ArticleVariant("en", "SYN-ED Erased Hero", "SYN", LATER));

        events.ingest(hero.toBuilder().version(3).newsConsent(false).build());
        assertThat(former(FORMER)).as("the withdrawal works for the future only").isPositive();

        events.ingest(hero.toBuilder().version(4).newsConsent(false).pseudonymized(true).deleted(Instant.now()).build());
        assertThat(former(FORMER)).isZero();
        assertThat(former("SYN-ED Erased Hero")).isZero();

        // the editor removes the name: the removed text does not come back into the change log
        about = articles.findById(about.id()).orElseThrow();
        assertThat(about.variants().get("en").text()).isEqualTo(LATER);
        editor.saveVariant(EDITOR, about.id(), seen(about.id()), new ArticleVariant("en", "SYN-ED Somebody", "SYN", "SYN"));
        assertThat(former(LATER)).isZero();
        assertThat(former("SYN-ED Erased Hero")).isZero();
        assertThat(answer(path(about), role("ROLE_EDITOR"), 200)).doesNotContain("/changes");
    }

    /** The event of another object replaces a draft that linked the operative: its former text does not come back. */
    @Test
    void aLaterEventOfAnotherObjectBringsNoErasedNameBack() {
        SourceObject hero = data.source(SourceKind.OPERATIVE, "SYN-ED Linked Hero").toBuilder().newsConsent(true).version(2)
                .build();
        events.ingest(hero);
        SourceObject mission = data.source(SourceKind.MISSION, "SYN-ED Linking Mission");
        Article draft = articles.save(Article.draft(UUID.randomUUID(), EditorNewsData.FACTION, mission.ref(),
                new ArticleVariant("en", "SYN-ED Linking Mission", "SYN", "SYN"), mission.created()));
        events.ingest(mission.toBuilder().version(2).summary("[SYN-ED Linked Hero](https://dcis.example.org/operative/"
                + hero.ref().id() + ") wins").build());
        assertThat(articles.findById(draft.id()).orElseThrow().linkedOperatives()).containsExactly(hero.ref());
        assertThat(former("SYN-ED Linked Hero")).isPositive();

        events.ingest(hero.toBuilder().version(3).newsConsent(false).pseudonymized(true).deleted(Instant.now()).build());
        assertThat(former("SYN-ED Linked Hero")).isZero();
        events.ingest(mission.toBuilder().version(3).summary("Somebody wins").build());

        assertThat(articles.findById(draft.id()).orElseThrow().variants().get("en").text()).isEqualTo("Somebody wins");
        assertThat(former("SYN-ED Linked Hero")).isZero();
        assertThat(former(hero.ref().id().toString())).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_article_aud WHERE ? = ANY(linked_operatives)", Integer.class,
                hero.ref().id())).isZero();
    }

    @Test
    void theHistoryOffersThePageSizesAndKeepsTheOneOfTheAddress() throws Exception {
        // The change log keeps the texts of this test, so it does not use those that the other tests count.
        Article article = data.draft(SourceKind.MISSION, "SYN-ED Sizes");
        assertThat(answer(path(article), role("ROLE_EDITOR"), 200)).doesNotContain("<select");
        for (int number = 0; number <= PageSize.HISTORY.limit(); number++) {
            editor.saveVariant(EDITOR, article.id(), seen(article.id()),
                    new ArticleVariant("en", "SYN-ED Sizes", "SYN", "SYN-ED text " + number));
        }

        assertThat(answer(path(article), role("ROLE_EDITOR"), 200)).contains("<option value=\"10\" selected>",
                path(article) + "?page=2\"");
        assertThat(answer(path(article) + "?size=10", role("ROLE_EDITOR"), 200)).contains(
                path(article) + "?page=2&amp;size=10\"");
        assertThat(answer(path(article) + "?size=25", role("ROLE_EDITOR"), 200))
                .contains("<option value=\"25\" selected>").doesNotContain("?page=2");
    }
}
