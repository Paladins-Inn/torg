/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.application.port.in.ArticleDeletionCommand;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The deletion of articles from the work list against the database (ADR-065): the question, the deletion with the images, the
 * scope of the editor, articles that changed since the question, the way back, and no new draft after a later event.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class EditorDeletionIT {
    private static final RequestPostProcessor EDITOR = user(EditorNewsData.EDITOR)
            .authorities(new SimpleGrantedAuthority("ROLE_EDITOR_synthetic-faction"),
                    new UserProfileAuthority(EditorNewsData.EDITOR_PROFILE));
    private static final RequestPostProcessor FOREIGN = user("syn-foreign")
            .authorities(new SimpleGrantedAuthority("ROLE_EDITOR_other-faction"));
    private static final String QUESTION = "/editor/delete";
    private static final String CONFIRM = "/editor/delete/confirm";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private ArticleDeletionCommand deletion;
    @Autowired
    private SourceEventCommand events;
    @Autowired
    private ImageCommand images;
    @Autowired
    private ImageQuery stored;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private MockHttpSession session;
    private EditorNewsData data;
    private Article draft;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        session = new MockHttpSession();
        EditorNewsData.remove(jdbc);
        EditorNewsData.profile(jdbc);
        data = new EditorNewsData(sources, articles);
        draft = data.draft(SourceKind.MISSION, "SYN-ED Mission");
    }

    @AfterEach
    void tearDown() {
        EditorNewsData.remove(jdbc);
    }

    private MockHttpServletRequestBuilder as(final MockHttpServletRequestBuilder request) {
        return request.with(EDITOR).with(csrf()).session(session).header("Accept-Language", "en-GB");
    }

    private String page(final MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(as(request)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static String value(final Article article) {
        return article.id() + ":" + article.state() + ":" + (article.notice() == null ? "" : article.notice());
    }

    private Article withImage(final Article article) {
        UUID image = images.upload(EditorNewsData.png(20, 20),
                new ImageCaller(EditorNewsData.EDITOR_PROFILE.toString(), false)).getId();
        return articles.save(article.attachImage(image, Instant.now()));
    }

    private Article changed(final Article article, final ArticleState state) {
        return articles.save(article.toBuilder().state(state).build());
    }

    @Test
    void theLinkOfARowAsksForOneArticle() throws Exception {
        assertThat(page(get("/editor?kind=mission&size=50"))).contains(
                "href=\"/editor/delete?faction=synthetic-faction&amp;kind=mission&amp;size=50&amp;page=1&amp;article="
                        + draft.id() + "\"", "Delete SYN-ED Mission", "name=\"article\" value=\"" + draft.id()
                        + "\" aria-label=\"Select SYN-ED Mission\"", "id=\"cen-select-all\"");

        String html = page(get(QUESTION).param("article", draft.id().toString()).param("faction", "synthetic-faction")
                .param("kind", "mission").param("page", "2"));

        assertThat(html).contains("<h1 class=\"cen-page-title\">Delete this article?</h1>", "SYN-ED Mission",
                "Mission · Draft", "action=\"/editor/delete/confirm\"", "name=\"article\" value=\"" + value(draft) + "\"",
                "<input type=\"hidden\" name=\"kind\" value=\"mission\">", "<input type=\"hidden\" name=\"page\" value=\"2\">",
                "href=\"/editor?faction=synthetic-faction&amp;kind=mission&amp;page=2\"", "bi bi-trash", "bi bi-x-lg",
                "href=\"/editor/delete?faction=synthetic-faction&amp;kind=mission&amp;page=2&amp;article=" + draft.id()
                        + "&amp;lang=de\"")
                .doesNotContain("cen-delete-published", "no longer exist");
        assertThat(articles.findById(draft.id())).as("the question deletes nothing").contains(draft);
    }

    @Test
    void theButtonOfASelectionAsksWithAWarningForPublishedArticles() throws Exception {
        Article released = articles.save(data.draft(SourceKind.REPORT, "SYN-ED Report").release(Instant.now())
                .noticed(SourceNotice.SOURCE_DELETED, Instant.now()));

        String html = page(post(QUESTION).param("tab", "published").param("article", released.id().toString(),
                draft.id().toString(), UUID.randomUUID().toString(), "no-id"));

        assertThat(html).contains("Delete these 2 articles?", "Published articles among them: 1.",
                "Selected articles that no longer exist: 1.", "Report · Released", value(released), value(draft),
                "The source was deleted in the DCIS.", "href=\"/editor?tab=published&amp;page=1&amp;lang=de\"");
        assertThat(html.indexOf("SYN-ED Report")).isLessThan(html.indexOf("SYN-ED Mission"));
    }

    @ParameterizedTest
    @EnumSource(ArticleState.class)
    void theAnswerDeletesTheArticleWithItsImagesAndLeadsBack(final ArticleState state) throws Exception {
        Article article = changed(withImage(draft), state);

        mvc.perform(as(post(CONFIRM)).param("article", value(article)).param("faction", "synthetic-faction")
                        .param("tab", "published").param("kind", "mission").param("notice", "true").param("size", "50")
                        .param("page", "2"))
                .andExpect(redirectedUrl(
                        "/editor?faction=synthetic-faction&tab=published&kind=mission&notice=true&size=50&page=2"));

        assertThat(articles.findById(article.id())).isEmpty();
        assertThat(stored.findDetails(article.images().getFirst())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_article_variant WHERE article_id = ?", Integer.class,
                article.id())).isZero();
        assertThat(page(get("/editor?tab=published&kind=mission&notice=true&size=50&page=2")))
                .contains("Deleted articles: 1.").doesNotContain("Articles not deleted");
    }

    @Test
    void articlesThatChangedAreSkippedAndTheOthersAreDeleted() throws Exception {
        Article outdated = data.draft(SourceKind.REPORT, "SYN-ED Report");
        Article noticed = data.draft(SourceKind.BRIEFING, "SYN-ED Briefing");
        Article other = withImage(data.draft(SourceKind.REPORT, "SYN-ED Other"));
        articles.save(outdated.release(Instant.now()));
        articles.save(noticed.noticed(SourceNotice.SOURCE_DELETED, Instant.now()));

        mvc.perform(as(post(CONFIRM)).param("article", value(outdated), value(noticed), value(draft), value(other), "x"))
                .andExpect(redirectedUrl("/editor?page=1"));

        assertThat(articles.findAll(java.util.List.of(outdated.id(), noticed.id(), draft.id(), other.id())))
                .extracting(Article::id).containsExactlyInAnyOrder(outdated.id(), noticed.id());
        assertThat(stored.findDetails(other.images().getFirst())).isEmpty();
        assertThat(page(get("/editor?page=1"))).containsSubsequence("Deleted articles: 2.", "Articles not deleted: 2.");
    }

    @Test
    void anArticleOfAnotherFactionCountsAsAMissingOne() throws Exception {
        for (String article : new String[] {draft.id().toString(), UUID.randomUUID().toString()}) {
            for (MockHttpServletRequestBuilder request : new MockHttpServletRequestBuilder[] {
                get(QUESTION).param("article", article), post(QUESTION).param("article", article),
                post(CONFIRM).param("article", article + ":DRAFT:")}) {
                MockHttpSession foreign = new MockHttpSession();
                mvc.perform(request.with(csrf()).with(FOREIGN).session(foreign).param("faction", "synthetic-faction"))
                        .andExpect(redirectedUrl("/editor?page=1"));
                String html = mvc.perform(get("/editor?page=1").with(FOREIGN).session(foreign)
                        .header("Accept-Language", "en-GB")).andReturn().getResponse().getContentAsString();
                assertThat(html).contains("Articles not deleted: 1.").doesNotContain("SYN-ED");
            }
        }
        assertThat(articles.findById(draft.id())).contains(draft);
    }

    @Test
    void withoutASelectionTheListSaysSo() throws Exception {
        for (MockHttpServletRequestBuilder request : new MockHttpServletRequestBuilder[] {
            get(QUESTION), post(QUESTION).param("article", "no-id"), post(CONFIRM), post(CONFIRM).param("article", "x")}) {
            mvc.perform(as(request).param("state", "DRAFT")).andExpect(redirectedUrl("/editor?state=DRAFT&page=1"));
            assertThat(page(get("/editor?state=DRAFT&page=1"))).contains("Select at least one article first.");
        }
    }

    @Test
    void oneRequestTakesAtMostTheLargestPage() throws Exception {
        String[] many = new String[PageSize.MAX_LIMIT + 1];
        for (int index = 0; index < many.length; index++) {
            many[index] = new UUID(1, index).toString();
        }
        mvc.perform(as(post(QUESTION)).param("article", many)).andExpect(status().isBadRequest());
        mvc.perform(as(post(CONFIRM)).param("article", many)).andExpect(status().isBadRequest());
    }

    @Test
    void theDeletionNeedsTheCsrfTokenAndAnEditorAndNeverAGetRequest() throws Exception {
        for (String path : new String[] {QUESTION, CONFIRM}) {
            mvc.perform(post(path).with(EDITOR).param("article", value(draft))).andExpect(status().isForbidden());
            mvc.perform(post(path).with(csrf()).with(user("syn-reader").roles("READER")).param("article", value(draft)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(as(get(CONFIRM)).param("article", value(draft))).andExpect(status().is4xxClientError());
        assertThat(articles.findById(draft.id())).contains(draft);
    }

    /** An update of the DCIS never brings a deleted article back; the source copy stays. */
    @Test
    void noLaterEventCreatesTheArticleAgain() {
        deletion.delete(new de.paladinsinn.torg.cen.domain.EditorCaller(null, true, java.util.Set.of()),
                Map.of(draft.id(), SeenArticle.of(draft)));
        SourceObject source = sources.find(draft.source()).orElseThrow().source();

        for (int version = 2; version <= 3; version++) {
            events.ingest(source.toBuilder().version(version).summary("SYN-ED new " + version).build());
        }

        assertThat(articles.findBySource(draft.source())).isEmpty();
    }
}
