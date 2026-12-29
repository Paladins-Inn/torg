/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import de.paladinsinn.torg.cen.application.port.in.WorkList;
import de.paladinsinn.torg.cen.application.port.in.WorkListTab;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Every route of the editor area against the real use cases, the database, and the templates (ADR-065): the work list,
 * the editing page, saving, releasing, withdrawing, the notice, the images, the links, the preview, the scope of the
 * editor, CSRF, and outdated pages that never change a published text or pass an unread notice.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class EditorPagesIT {
    private static final RequestPostProcessor EDITOR = user(EditorNewsData.EDITOR)
            .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                    "ROLE_EDITOR_synthetic-faction"), new UserProfileAuthority(EditorNewsData.EDITOR_PROFILE));
    private static final RequestPostProcessor FOREIGN = user("syn-foreign")
            .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                    "ROLE_EDITOR_other-faction"));
    private static final String UNSAVED = "SYN-ED unsaved words";
    private static final byte[] PNG = EditorNewsData.png(40, 40);

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SourcePersistencePort sources;
    @Autowired
    private ArticlePersistencePort articles;
    @Autowired
    private ImageQuery images;
    @Autowired
    private SourceEventCommand events;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private Article draft;
    /** What an outdated page showed; {@code null} for a page that is opened now. */
    private SeenArticle shown;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        EditorNewsData.remove(jdbc);
        EditorNewsData.profile(jdbc);
        draft = new EditorNewsData(sources, articles).draft(SourceKind.MISSION, "SYN-ED Mission");
    }

    @AfterEach
    void tearDown() {
        EditorNewsData.remove(jdbc);
    }

    private Article stored() {
        return articles.findById(draft.id()).orElseThrow();
    }

    private String page(final String path) throws Exception {
        return mvc.perform(get(path).with(EDITOR).header("Accept-Language", "en-GB")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private void shown(final MockMultipartHttpServletRequestBuilder form) {
        SeenArticle seen = shown == null ? SeenArticle.of(stored()) : shown;
        form.param("state", seen.state().name())
                .param("notice", seen.notice() == null ? "" : seen.notice().name());
    }

    /** A form of the editing page as it is now, or as it was when it showed {@link #shown}. */
    private MockMultipartHttpServletRequestBuilder form(final String action) {
        MockMultipartHttpServletRequestBuilder form =
                multipart(HttpMethod.POST, "/editor/articles/" + draft.id() + action);
        form.with(csrf()).with(EDITOR).header("Accept-Language", "en-GB").param("language", "en");
        shown(form);
        return form;
    }

    private MockMultipartHttpServletRequestBuilder text(final MockMultipartHttpServletRequestBuilder form,
                                                        final String title, final String teaser, final String text) {
        form.param("title", title).param("teaser", teaser).param("text", text);
        return form;
    }

    private MockMultipartHttpServletRequestBuilder unchanged(final String action) {
        return text(form(action), "SYN-ED Mission", "SYN-ED teaser.", "SYN-ED text.");
    }

    private MockMultipartHttpServletRequestBuilder unsaved(final String action) {
        return text(form(action), "SYN-ED Mission", "SYN-ED teaser.", UNSAVED);
    }

    private static MockMultipartFile file(final byte[] data) {
        return new MockMultipartFile("newImageFile", "syn.png", "image/png", data);
    }

    private String answer(final MockMultipartHttpServletRequestBuilder form, final int status) throws Exception {
        return mvc.perform(form).andExpect(status().is(status)).andReturn().getResponse().getContentAsString();
    }

    private void redirected(final MockMultipartHttpServletRequestBuilder form, final String language)
            throws Exception {
        mvc.perform(form).andExpect(redirectedUrl("/editor/articles/" + draft.id() + "?language=" + language));
    }

    private static int count(final String html, final String regex) {
        return (int) Pattern.compile(regex).matcher(html).results().count();
    }

    // The work list

    private static int rows(final String html) {
        return count(html, "<tr class=\"cen-work-entry\">");
    }

    @Test
    void theWorkListShowsTheArticlesOfTheFactionInTwoTabs() throws Exception {
        EditorNewsData data = new EditorNewsData(sources, articles);
        Article point = data.draft(SourceKind.DECISION_POINT, "SYN-ED Point");
        Article released = data.draft(SourceKind.REPORT, "SYN-ED Report");
        articles.save(released.release(Instant.now()).noticed(SourceNotice.SOURCE_DELETED, Instant.now()));
        Article untitled = data.draft(SourceKind.BRIEFING, "SYN-ED Briefing");
        articles.save(untitled.withVariant(new ArticleVariant("en", "", "", ""), Instant.now()));
        Map<ArticleState, Long> counts = articles.countByState(
                new ArticleFilter(EditorNewsData.FACTION, null, null, false));
        String unpublished = "Unpublished (" + WorkList.count(counts, WorkListTab.UNPUBLISHED.states()) + ")";
        String published = "Published (" + WorkList.count(counts, WorkListTab.PUBLISHED.states()) + ")";

        String html = page("/editor?faction=synthetic-faction");

        assertThat(html).contains("<h1 class=\"cen-page-title\">Articles: Synthetic Faction</h1>",
                "href=\"/editor/articles/" + draft.id() + "\"><i class=\"bi bi-pencil\" aria-hidden=\"true\"></i>"
                        + "<span class=\"visually-hidden\">Edit SYN-ED Mission</span></a>", "SYN-ED Point", "Untitled article",
                "class=\"nav-link active\" href=\"/editor?faction=synthetic-faction&amp;page=1\" aria-current=\"page\">"
                        + unpublished + "</a>",
                "class=\"nav-link\" href=\"/editor?faction=synthetic-faction&amp;tab=published&amp;page=1\">" + published
                        + "</a>",
                "<td>Draft</td>", "<td>In work</td>", "<option value=\"WITHDRAWN\">",
                "24 Dec 2026", "unless an editor changes it", ">Never</td>", "action=\"/logout\"", "name=\"_csrf\"")
                .doesNotContain("SYN-ED Report", "<option value=\"RELEASED\"");
        assertThat(count(html, "<h1[ >]")).isEqualTo(1);
        assertThat(page("/editor")).contains("Articles: Synthetic Faction");
        assertThat(point.state()).isEqualTo(ArticleState.DRAFT);

        assertThat(page("/editor?tab=published")).contains("SYN-ED Report", "The source was deleted in the DCIS.",
                "aria-current=\"page\">" + published, "<input type=\"hidden\" name=\"tab\" value=\"published\">")
                .doesNotContain("SYN-ED Mission", "cen-filter-state", ">Expiry<", ">State<");
        assertThat(page("/editor?state=IN_EDIT")).contains("Untitled article",
                "Articles found: " + counts.get(ArticleState.IN_EDIT) + ".",
                "<option value=\"IN_EDIT\" selected>", unpublished).doesNotContain("SYN-ED Mission");
        assertThat(page("/editor?kind=decision-point")).contains("SYN-ED Point",
                "Unpublished (" + WorkList.count(articles.countByState(new ArticleFilter(EditorNewsData.FACTION, null,
                        SourceKind.DECISION_POINT, false)), WorkListTab.UNPUBLISHED.states()) + ")",
                "href=\"/editor?faction=synthetic-faction&amp;tab=published&amp;kind=decision-point&amp;page=1\"")
                .doesNotContain("SYN-ED Mission");
        assertThat(page("/editor?notice=true&state=WITHDRAWN&kind=mission")).contains("There are no articles with this choice.")
                .doesNotContain("<table");
        assertThat(page("/editor?notice=true&tab=published")).contains("SYN-ED Report");
        assertThat(page("/editor?tab=unknown&state=RELEASED&kind=unknown")).contains("SYN-ED Mission", "SYN-ED Point")
                .doesNotContain("SYN-ED Report");
    }

    @Test
    void theWorkListHasPagesThatKeepTheFilterAndThePageSize() throws Exception {
        assertThat(page("/editor")).doesNotContain("cen-pager");
        EditorNewsData data = new EditorNewsData(sources, articles);
        int size = PageSize.LIST.limit();
        data.fillDrafts(SourceKind.MISSION, size + 1);
        articles.save(data.draft(SourceKind.REPORT, "SYN-ED Report").release(Instant.now()));
        long total = WorkList.count(articles.countByState(new ArticleFilter(EditorNewsData.FACTION, null, null, false)),
                WorkListTab.UNPUBLISHED.states());
        String found = "Articles found: " + total + ".";

        String first = page("/editor");
        assertThat(rows(first)).isEqualTo(size);
        assertThat(first).contains(found, "Page 1 of 2", "href=\"/editor?faction=synthetic-faction&amp;page=2\"",
                "href=\"/editor?faction=synthetic-faction&amp;page=1&amp;lang=de\"", "<option value=\"25\" selected>");

        String second = page("/editor?page=2");
        assertThat(rows(second)).isEqualTo((int) total - size);
        assertThat(second).contains(found, "Page 2 of 2", "aria-current=\"page\"");
        for (String outside : new String[] {"99", "99999999999"}) {
            assertThat(page("/editor?page=" + outside)).contains("99".equals(outside) ? "Page 2 of 2" : "Page 1 of 2");
        }
        assertThat(page("/editor?page=-1")).contains("Page 1 of 2");

        String filtered = page("/editor?faction=synthetic-faction&state=DRAFT&kind=mission&size=10&page=3");
        assertThat(filtered).contains("Articles found: 26.",
                "href=\"/editor?faction=synthetic-faction&amp;state=DRAFT&amp;kind=mission&amp;size=10&amp;page=1\"",
                "href=\"/editor?faction=synthetic-faction&amp;state=DRAFT&amp;kind=mission&amp;size=10&amp;page=3&amp;lang=de\"",
                "href=\"/editor?faction=synthetic-faction&amp;tab=published&amp;kind=mission&amp;size=10&amp;page=1\"",
                "<input type=\"hidden\" name=\"size\" value=\"10\">");
        assertThat(rows(filtered)).isEqualTo(6);
        String all = page("/editor?kind=mission&size=all");
        assertThat(rows(all)).isEqualTo(26);
        assertThat(all).contains("Page 1 of 1", "<option value=\"all\" selected>All</option>")
                .doesNotContain("aria-label=\"Next\"");
    }

    @Test
    void theWorkListOfAnotherFactionDoesNotExist() throws Exception {
        for (String faction : new String[] {"delphi-council", "unknown-faction"}) {
            String html = mvc.perform(get("/editor").param("faction", faction).with(EDITOR))
                    .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
            assertThat(html).contains("cen-page-title").doesNotContain("SYN-ED");
        }
        mvc.perform(get("/editor/session").with(EDITOR)).andExpect(status().isNoContent());
    }

    // The editing page

    @Test
    void theEditingPageShowsTheVariantTheLanguagesAndTheSourceFacts() throws Exception {
        String html = page("/editor/articles/" + draft.id());

        assertThat(html).contains("<h1 class=\"cen-page-title\">Edit: SYN-ED Mission</h1>",
                "name=\"state\" value=\"DRAFT\"", "name=\"notice\" value=\"\"", "name=\"language\" value=\"en\"",
                "name=\"title\" value=\"SYN-ED Mission\" maxlength=\"200\" lang=\"en\"", "SYN-ED teaser.</textarea>",
                "SYN-ED text.</textarea>", "id=\"f-text\"", "(required for the release)", "not yet written", "complete",
                "SYN-ED summary of SYN-ED Mission", "24 Dec 2026", "Synthetic Faction",
                "href=\"https://dcis.example.org/missions/", "id=\"cen-live\"", "id=\"cen-release\"",
                "name=\"newImageUrl\"", "/editor/articles/" + draft.id() + "?language=en&amp;lang=de")
                .doesNotContain("name=\"version\"", "id=\"cen-withdraw\"", "cen-error-summary", "id=\"cen-conflict\"", "data-torg-message",
                        "data-cen-unsaved=", "aria-invalid", "id=\"cen-original-text\"");
        assertThat(count(html, "aria-live=")).isEqualTo(1);
        assertThat(count(html, "<h1[ >]")).isEqualTo(1);

        String french = page("/editor/articles/" + draft.id() + "?language=fr&lang=de");
        assertThat(french).contains("<html lang=\"de\"", "name=\"language\" value=\"fr\"", "lang=\"fr\"",
                "id=\"cen-original-text\"", "Englischer Text", "Bearbeiten: SYN-ED Mission",
                "Mit Escape und danach Tab");
    }

    @Test
    void anArticleWithoutItsSourceStillHasAPage() throws Exception {
        jdbc.update("ALTER TABLE cen_article DROP CONSTRAINT cen_article_source_fk");
        try {
            jdbc.update("DELETE FROM cen_source WHERE source_id = ?", draft.source().id());
            assertThat(page("/editor/articles/" + draft.id())).contains("Source facts", "SYN-ED text.");
        } finally {
            EditorNewsData.remove(jdbc);
            jdbc.update("ALTER TABLE cen_article ADD CONSTRAINT cen_article_source_fk FOREIGN KEY (source_kind, source_id)"
                    + " REFERENCES cen_source (kind, source_id)");
        }
    }

    @Test
    void anUnknownLanguageOrArticleIsNotFound() throws Exception {
        for (String path : new String[] {"/editor/articles/" + draft.id() + "?language=xx",
            "/editor/articles/" + UUID.randomUUID()}) {
            mvc.perform(get(path).with(EDITOR)).andExpect(status().isNotFound());
        }
        assertThat(answer(text(form("/save"), "t", "t", "t").param("language", "en"), 302)).isEmpty();
        MockMultipartHttpServletRequestBuilder unknown =
                multipart(HttpMethod.POST, "/editor/articles/" + draft.id() + "/save");
        unknown.with(csrf()).with(EDITOR).param("language", "xx");
        mvc.perform(unknown).andExpect(status().isNotFound());
    }

    // Scope and CSRF of every route

    @ParameterizedTest
    @ValueSource(strings = {"/save", "/release", "/withdraw", "/acknowledge", "/images", "/images/inline",
        "/images/00000000-0000-4000-8000-000000000001/remove", "/links", "/preview", "/delete-variant",
        "/delete-variant?deletion=confirm", "/delete-variant?deletion=cancel"})
    void everyActionNeedsTheScopeOfTheArticleAndTheCsrfToken(final String action) throws Exception {
        String path = "/editor/articles/" + draft.id() + action;
        MockMultipartHttpServletRequestBuilder foreign = multipart(HttpMethod.POST, path);
        foreign.file(file(PNG)).with(csrf()).with(FOREIGN).param("language", "en")
                .param("title", "SYN-ED sent title").param("teaser", "").param("text", UNSAVED);

        String html = answer(foreign, 404);

        assertThat(html).doesNotContain("SYN-ED text.", "SYN-ED Mission");
        if (!action.endsWith("inline")) {
            // the text of the editor comes back
            assertThat(html).contains(UNSAVED, "SYN-ED sent title", "readonly");
        }
        MockMultipartHttpServletRequestBuilder withoutToken = multipart(HttpMethod.POST, path);
        mvc.perform(withoutToken.with(EDITOR).param("language", "en"))
                .andExpect(status().isForbidden());
        MockMultipartHttpServletRequestBuilder reader = multipart(HttpMethod.POST, path);
        mvc.perform(reader.with(csrf()).with(user("syn-reader").roles("READER"))).andExpect(status().isForbidden());
        assertThat(stored()).isEqualTo(draft);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_image WHERE owner_name = '[deleted]'",
                Integer.class)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/editor", "/editor/session", "/editor/links", "/editor/codex-link"})
    void theReadingRoutesNeedAnEditor(final String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isForbidden());
        mvc.perform(get(path).with(user("syn-reader").roles("READER"))).andExpect(status().isForbidden());
        mvc.perform(get("/editor/articles/" + draft.id()).with(FOREIGN)).andExpect(status().isNotFound());
    }

    // Saving, releasing, withdrawing

    @Test
    void aTranslationIsSavedAndTheResultIsShownAfterTheRedirect() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MockMultipartHttpServletRequestBuilder french =
                multipart(HttpMethod.POST, "/editor/articles/" + draft.id() + "/save");
        french.with(csrf()).with(EDITOR).session(session).param("language", "fr");
        shown(french);
        redirected(text(french, "SYN Titre", "SYN accroche", "a\r\nb"), "fr");

        assertThat(stored().state()).isEqualTo(ArticleState.IN_EDIT);
        assertThat(stored().variants().get("fr").text()).isEqualTo("a\nb");
        String html = mvc.perform(get("/editor/articles/" + draft.id() + "?language=fr").session(session).with(EDITOR)
                .header("Accept-Language", "en-GB")).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("torg-toast-success", "The article is saved.", "SYN Titre");
    }

    /** Another editor released the article meanwhile: a save of the draft would change the published text unseen. */
    @Test
    void aFormOfADraftNeverChangesAPublishedText() throws Exception {
        shown = SeenArticle.of(draft);
        articles.save(draft.withVariant(new ArticleVariant("en", "SYN-ED Other", "SYN-ED teaser.",
                "SYN-ED text of another editor."), Instant.now()).release(Instant.now()));

        for (String action : new String[] {"/save", "/release"}) {
            String html = answer(unsaved(action), 409);
            assertThat(html).as(action).contains("The article changed while you edited it", UNSAVED,
                    "SYN-ED text of another editor.</textarea>", "id=\"cen-stored-text\"",
                    "name=\"state\" value=\"RELEASED\"", "data-cen-unsaved=\"true\"");
        }
        assertThat(page("/news/" + draft.id())).contains("SYN-ED text of another editor.").doesNotContain(UNSAVED);

        shown = null;
        redirected(unsaved("/save"), "en");
        assertThat(stored().variants().get("en").text()).isEqualTo(UNSAVED);
    }

    @Test
    void theLastSaveOfADraftWins() throws Exception {
        articles.save(draft.withVariant(new ArticleVariant("en", "SYN-ED Other", "SYN-ED teaser.",
                "SYN-ED text of another editor."), Instant.now()));

        redirected(unsaved("/save"), "en");

        assertThat(stored().variants().get("en").text()).isEqualTo(UNSAVED);
    }

    @Test
    void anUnreadNoticeStopsTheSaveTheReleaseAndItsAcknowledgement() throws Exception {
        shown = SeenArticle.of(draft);
        articles.save(draft.noticed(SourceNotice.SOURCE_CONSENT_ENDED, Instant.now()));

        for (String action : new String[] {"/save", "/release", "/acknowledge"}) {
            assertThat(answer(unchanged(action), 409)).as(action).contains("The text in this language did not change",
                    "The handler of an operative no longer consents", "name=\"notice\" value=\"SOURCE_CONSENT_ENDED\"")
                    .doesNotContain("id=\"cen-stored-text\"");
        }
        MockMultipartHttpServletRequestBuilder french =
                multipart(HttpMethod.POST, "/editor/articles/" + draft.id() + "/save");
        french.with(csrf()).with(EDITOR).param("language", "fr").param("text", UNSAVED);
        shown(french);
        assertThat(answer(french, 409)).as("a language without a stored text").contains(UNSAVED)
                .doesNotContain("id=\"cen-stored-text\"");
        assertThat(stored().notice()).isEqualTo(SourceNotice.SOURCE_CONSENT_ENDED);
        assertThat(stored().state()).isEqualTo(ArticleState.DRAFT);
    }

    @Test
    void tooLongTextsAreRefusedAtTheirFields() throws Exception {
        MockMultipartHttpServletRequestBuilder form = text(form("/save"), "x".repeat(201), "x".repeat(2001),
                "x".repeat(50001));
        String html = answer(form.param("titleImageAlt", "x".repeat(251)), 422);

        assertThat(html).contains("id=\"cen-error-summary\"", "href=\"#f-title\"", "href=\"#f-teaser\"",
                "href=\"#f-text\"", "href=\"#f-title-image-alt\"", "The title has 201 characters; at most 200",
                "aria-describedby=\"f-title-error\"", "aria-describedby=\"f-title-image-alt-error f-title-image-alt-help\"",
                "id=\"f-text-error\"");
        assertThat(count(html, "aria-invalid=\"true\"")).isEqualTo(4);
        assertThat(stored()).isEqualTo(draft);
        assertThat(answer(text(form("/preview"), "x".repeat(201), "", ""), 422)).contains("cen-error-summary");
    }

    @Test
    void aReleaseSavesTheTextAndPublishesTheArticle() throws Exception {
        redirected(unsaved("/release"), "en");

        assertThat(stored().state()).isEqualTo(ArticleState.RELEASED);
        assertThat(page("/?faction=synthetic-faction")).contains("SYN-ED Mission");
        assertThat(page("/news/" + draft.id())).contains(UNSAVED);
        String html = page("/editor/articles/" + draft.id());
        assertThat(html).contains("id=\"cen-withdraw\"", "Save and publish the changes",
                "href=\"/news/" + draft.id() + "?faction=synthetic-faction\"").doesNotContain("id=\"cen-release\"");
        // a second release is not possible in this state
        assertThat(answer(unsaved("/release"), 422)).contains(
                "This action is not possible in the state of the article.");
    }

    @Test
    void aDraftIsReleasedWithoutAChangeAndAWithdrawnArticleAgain() throws Exception {
        redirected(unchanged("/release"), "en");
        assertThat(stored().edited()).isFalse();
        redirected(unchanged("/withdraw"), "en");
        assertThat(stored().state()).isEqualTo(ArticleState.WITHDRAWN);
        assertThat(page("/editor/articles/" + draft.id())).contains("Withdrawn: readers do not see");
        redirected(unchanged("/release"), "en");
        assertThat(stored().state()).isEqualTo(ArticleState.RELEASED);
    }

    @Test
    void anIncompleteArticleIsSavedButNotReleased() throws Exception {
        String html = answer(text(form("/release"), " ", "", ""), 422);

        assertThat(html).contains("Enter a title.", "Enter a teaser.", "Enter an article text.", "href=\"#f-text\"",
                "Untitled article");
        assertThat(stored().state()).isEqualTo(ArticleState.IN_EDIT);
        assertThat(stored().version()).isEqualTo(1);
        assertThat(answer(text(form("/release"), "SYN", "SYN", ""), 422)).contains("Enter an article text.")
                .doesNotContain("Enter a title.", "Enter a teaser.");
    }

    @Test
    void aWithdrawalKeepsUnsavedTextInTheFormAndDoesNotPublishIt() throws Exception {
        articles.save(draft.release(Instant.now()));

        String html = answer(unsaved("/withdraw"), 200);

        assertThat(html).contains(UNSAVED, "The article is withdrawn.", "Your text in the form is not saved yet.",
                "name=\"state\" value=\"WITHDRAWN\"", "data-cen-unsaved=\"true\"", "id=\"cen-release\"");
        assertThat(stored().state()).isEqualTo(ArticleState.WITHDRAWN);
        assertThat(stored().variants().get("en").text()).isEqualTo("SYN-ED text.");
        mvc.perform(get("/news/" + draft.id())).andExpect(status().isNotFound());
        assertThat(answer(unsaved("/withdraw"), 422)).contains(UNSAVED, "not possible in the state");
    }

    @Test
    void aNoticeIsAcknowledged() throws Exception {
        articles.save(draft.noticed(SourceNotice.SOURCE_CHANGED, Instant.now()));
        assertThat(page("/editor/articles/" + draft.id())).contains("Acknowledge the notice",
                "The source changed after the article was edited.");

        redirected(unchanged("/acknowledge"), "en");

        assertThat(stored().notice()).isNull();
    }

    // Deleting the text in one language

    /** Saves a German text, so the article has two languages. */
    private void translated() {
        draft = articles.save(draft.withVariant(new ArticleVariant("de", "SYN Titel", "SYN Anreisser", "SYN Text"),
                Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)));
    }

    private MockMultipartHttpServletRequestBuilder deletion(final String language, final String answer,
                                                            final RequestPostProcessor user) {
        MockMultipartHttpServletRequestBuilder form =
                multipart(HttpMethod.POST, "/editor/articles/" + draft.id() + "/delete-variant");
        form.with(user).header("Accept-Language", "en-GB").param("language", language)
                .param("deletion", answer).param("title", "SYN Titel").param("teaser", "SYN Anreisser")
                .param("text", UNSAVED);
        shown(form);
        return form;
    }

    private MockMultipartHttpServletRequestBuilder deletion(final String language, final String answer) {
        MockMultipartHttpServletRequestBuilder form = deletion(language, answer, EDITOR);
        form.with(csrf());
        return form;
    }

    @Test
    void nobodyDeletesATextWithoutTheScopeOrTheToken() throws Exception {
        translated();
        for (String answer : new String[] {"", "confirm", "cancel"}) {
            MockMultipartHttpServletRequestBuilder foreign = deletion("de", answer, FOREIGN);
            foreign.with(csrf());
            assertThat(answer(foreign, 404)).as(answer).contains(UNSAVED).doesNotContain("SYN Text<");
            MockMultipartHttpServletRequestBuilder reader = deletion("de", answer, user("syn-reader").roles("READER"));
            reader.with(csrf());
            mvc.perform(reader).andExpect(status().isForbidden());
            MockMultipartHttpServletRequestBuilder administrator =
                    deletion("de", answer, user("syn-admin").roles("ADMIN"));
            administrator.with(csrf());
            mvc.perform(administrator).andExpect(status().isForbidden());
            mvc.perform(deletion("de", answer, EDITOR)).andExpect(status().isForbidden());
        }
        assertThat(stored()).isEqualTo(draft);
        shown = SeenArticle.of(draft);
        articles.save(draft.release(Instant.now()));
        assertThat(answer(deletion("de", "confirm"), 409)).contains("The article changed while you edited it", UNSAVED,
                "SYN Text</textarea>");
    }

    @Test
    void theDeletionAsksFirstAndKeepsTheUnsavedText() throws Exception {
        translated();
        assertThat(page("/editor/articles/" + draft.id() + "?language=de")).contains("id=\"cen-delete-variant\"");
        assertThat(page("/editor/articles/" + draft.id() + "?language=fr"))
                .doesNotContain("id=\"cen-delete-variant\"");

        String question = answer(deletion("de", ""), 200);

        assertThat(question).contains("Delete the text in this language (Deutsch)?", UNSAVED,
                "name=\"deletion\" value=\"confirm\"", "name=\"deletion\" value=\"cancel\"",
                "data-cen-unsaved=\"true\"").doesNotContain("The English text came from the source.",
                "id=\"cen-delete-variant\"");
        assertThat(count(question, "data-cen-focus")).isEqualTo(1);
        assertThat(answer(deletion("en", ""), 200)).contains("The English text came from the source.");
        assertThat(answer(deletion("de", "cancel"), 200)).contains("The text is not deleted.", UNSAVED,
                "id=\"cen-delete-variant\"");
        assertThat(stored()).isEqualTo(draft);
    }

    @Test
    void aConfirmedDeletionRemovesTheTextAndLeavesTheLanguageUnwritten() throws Exception {
        translated();
        MockHttpSession session = new MockHttpSession();

        redirected((MockMultipartHttpServletRequestBuilder) deletion("de", "confirm").session(session), "de");

        assertThat(stored().variants()).containsOnlyKeys("en");
        assertThat(stored().version()).isEqualTo(2);
        String html = mvc.perform(get("/editor/articles/" + draft.id() + "?language=de").session(session).with(EDITOR)
                .header("Accept-Language", "en-GB")).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("torg-toast-success", "The text in this language is deleted.")
                .doesNotContain(UNSAVED, "SYN Titel", "id=\"cen-delete-variant\"", "data-cen-unsaved=");
        assertThat(count(html, "not yet written")).isEqualTo(3);
    }

    @Test
    void anUnsavedTitleImageSurvivesTheDeletion() throws Exception {
        UUID image = upload();
        draft = stored();
        translated();

        String html = answer((MockMultipartHttpServletRequestBuilder) deletion("de", "confirm")
                .param("titleImage", image.toString()), 200);

        assertThat(html).contains("The text in this language is deleted.", "Your text in the form is not saved yet.",
                "data-cen-unsaved=\"true\"").doesNotContain(UNSAVED);
        assertThat(stored().variants()).containsOnlyKeys("en");
        assertThat(stored().titleImage()).isNull();
    }

    @Test
    void theLastTextAndTheLastCompleteTextStayWithAReason() throws Exception {
        for (String answer : new String[] {"", "confirm"}) {
            assertThat(answer(deletion("en", answer), 422)).contains("id=\"cen-error-summary\"",
                    "This is the only text of the article", UNSAVED, "href=\"#cen-article-state\"");
            assertThat(answer(deletion("fr", answer), 422)).contains("There is no stored text in this language.");
        }
        draft = articles.save(draft.withVariant(new ArticleVariant("de", "SYN Titel", "", ""), Instant.now())
                .release(Instant.now()));
        for (String answer : new String[] {"", "confirm"}) {
            assertThat(answer(deletion("en", answer), 422)).contains(
                    "This is the only complete text of a released article.", UNSAVED);
        }
        assertThat(stored().variants()).containsOnlyKeys("de", "en");
        assertThat(page("/news/" + draft.id())).contains("SYN-ED text.");
    }

    // Images

    private UUID upload() throws Exception {
        redirected((MockMultipartHttpServletRequestBuilder) unchanged("/images").file(file(PNG)), "en");
        return stored().images().getLast();
    }

    @Test
    void anImageIsUploadedChosenFramedAndShownWithItsAlternativeText() throws Exception {
        UUID image = upload();
        assertThat(page("/editor/articles/" + draft.id())).contains("Use image 1 as title image",
                "image:" + image, "name=\"framing-" + image + "Mode\"", "Remove image 1");
        String framing = "framing-" + image;
        MockMultipartHttpServletRequestBuilder release = unchanged("/release");
        release.param("titleImage", image.toString()).param("titleImageAlt", "SYN-ED red half")
                .param(framing + "Mode", "FOCAL_POINT").param(framing + "FocalX", "0").param(framing + "FocalY", "0");
        redirected(release, "en");

        assertThat(images.findDetails(image).orElseThrow().getFraming().focalX()).isZero();
        String detail = page("/news/" + draft.id());
        assertThat(detail).contains("cen-article-image", "src=\"/images/" + image + "\" alt=\"SYN-ED red half\"",
                // the image is square and the page shows 16:9 around the focal point at the top
                "width:100%;height:177.7778%;left:0%;top:0%;");
    }

    @Test
    void unsavedTextAndFramingsSurviveTheUploadAndTheRemovalOfAnImage() throws Exception {
        UUID first = upload();
        MockMultipartHttpServletRequestBuilder second = unsaved("/images");
        second.file(file(PNG)).param("titleImage", first.toString()).param("titleImageAlt", "SYN-ED alt");

        String added = answer(second, 200);
        assertThat(added).contains(UNSAVED, "The image is added.", "Your text in the form is not saved yet.",
                "Remove image 2", "value=\"SYN-ED alt\"", "value=\"" + first + "\" checked");

        MockMultipartHttpServletRequestBuilder framed = unchanged("/acknowledge");
        framed.param("framing-" + first + "Mode", "FOCAL_POINT").param("framing-" + first + "FocalX", "12.5");
        assertThat(answer(framed, 200)).contains("value=\"12.5\"", "not saved yet");

        MockMultipartHttpServletRequestBuilder removal = unsaved("/images/" + first + "/remove");
        removal.param("titleImage", first.toString()).param("titleImageAlt", "SYN-ED alt");
        String removed = answer(removal, 200);
        assertThat(removed).contains(UNSAVED, "The image is removed.", "id=\"f-title-image-none\" value=\"\" checked")
                .doesNotContain("SYN-ED alt", first.toString());
        assertThat(stored().images()).hasSize(1).doesNotContain(first);
        assertThat(images.findById(first)).isEmpty();

        // the image is gone, so the page of the editor is outdated
        assertThat(answer(unsaved("/images/" + first + "/remove"), 409)).contains(UNSAVED);
        redirected(unchanged("/images/" + stored().images().getFirst() + "/remove"), "en");
        assertThat(stored().images()).isEmpty();
    }

    @Test
    void aRefusedImageNamesItsReasonAndKeepsTheText() throws Exception {
        assertThat(answer(unsaved("/images"), 422)).contains("Choose an image first.", UNSAVED,
                "href=\"#f-new-image-file\"", "id=\"f-new-image-error\"");
        MockMultipartHttpServletRequestBuilder text = unsaved("/save");
        text.file(file("no image".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assertThat(answer(text, 422)).contains("The image was not accepted.", UNSAVED);
        MockMultipartHttpServletRequestBuilder address = unsaved("/images");
        address.param("newImageUrl", "https://localhost/syn.png");
        assertThat(answer(address, 422)).contains("This address is not allowed.", UNSAVED,
                "href=\"#f-new-image-url\"", "value=\"https://localhost/syn.png\"");
        assertThat(stored()).isEqualTo(draft);
    }

    @Test
    void savingTakesAChosenImageAndARefusedFormStoresNone() throws Exception {
        MockMultipartHttpServletRequestBuilder save = unsaved("/save");
        save.file(file(PNG));
        redirected(save, "en");
        assertThat(stored().images()).hasSize(1);
        assertThat(stored().variants().get("en").text()).isEqualTo(UNSAVED);

        MockMultipartHttpServletRequestBuilder refused = text(form("/save"), "x".repeat(201), "", "");
        refused.file(file(PNG));
        answer(refused, 422);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_image WHERE owner_name = ?", Integer.class,
                EditorNewsData.EDITOR_PROFILE.toString())).isEqualTo(1);

        MockMultipartHttpServletRequestBuilder foreignTitle = unsaved("/save");
        foreignTitle.param("titleImage", UUID.randomUUID().toString());
        assertThat(answer(foreignTitle, 422)).contains("Choose one of the images of the article as title image.");
    }

    @Test
    void anImageDroppedIntoTheTextComesBackAsListEntry() throws Exception {
        MockMultipartHttpServletRequestBuilder inline = form("/images/inline");
        inline.file(file(PNG));

        String item = answer(inline, 200);

        UUID image = stored().images().getFirst();
        assertThat(item).contains("data-cen-image=\"" + image + "\"",
                "data-cen-state=\"IN_EDIT\"", "Image 1")
                .doesNotContain("<html", "checked=\"true\"", "version");
        MockMultipartHttpServletRequestBuilder invalid = form("/images/inline");
        invalid.file(file(new byte[] {1, 2}));
        assertThat(answer(invalid, 422)).contains("The image was not accepted.");
        assertThat(stored().images()).hasSize(1);
    }

    // The messages of one click (ADR-024): one for each stored change, in the order of the changes

    /** The toasts of the page: the severity and the end of the code. */
    private static List<String> toasts(final String html) {
        return Pattern.compile("torg-toast-(\\w+) border-0.*?data-torg-toast-code=\"editor\\.message\\.([^\"]+)\"",
                Pattern.DOTALL).matcher(html).results().map(found -> found.group(1) + " " + found.group(2)).toList();
    }

    @Test
    void oneClickShowsTheMessageOfEveryChangeOnce() throws Exception {
        MockHttpSession session = new MockHttpSession();
        redirected((MockMultipartHttpServletRequestBuilder) unsaved("/release").file(file(PNG)).session(session), "en");

        String path = "/editor/articles/" + draft.id();
        String html = mvc.perform(get(path + "?language=en").session(session).with(EDITOR)).andReturn().getResponse()
                .getContentAsString();
        assertThat(toasts(html)).containsExactly("success image-added", "success saved", "success released");
        assertThat(html).containsSubsequence("data-bs-delay=\"6000\"", "data-bs-delay=\"12000\"",
                "data-bs-delay=\"18000\"");
        assertThat(toasts(mvc.perform(get(path).session(session).with(EDITOR)).andReturn().getResponse()
                .getContentAsString())).isEmpty();
    }

    @Test
    void aRefusedReleaseShowsTheStoredChangesAndTheError() throws Exception {
        String html = answer((MockMultipartHttpServletRequestBuilder) text(form("/release"), "SYN", "SYN", "")
                .file(file(PNG)), 422);

        assertThat(toasts(html)).containsExactly("success image-added", "success saved");
        assertThat(html).contains("Enter an article text.");
        assertThat(stored().state()).isEqualTo(ArticleState.IN_EDIT);
        assertThat(toasts(answer(text(form("/save"), "x".repeat(201), "", ""), 422))).isEmpty();
    }

    @Test
    void aTextThatIsNotStoredBesideAnotherChangeHasItsOwnWarning() throws Exception {
        Article hero = new EditorNewsData(sources, articles).draft(SourceKind.OPERATIVE, "SYN-ED Hero");
        redirected(unchanged("/release"), "en");
        String linked = "SYN-ED " + link(hero);

        String html = answer((MockMultipartHttpServletRequestBuilder) text(form("/save"), "SYN-ED Mission",
                "SYN-ED teaser.", linked).file(file(PNG)), 422);

        assertThat(toasts(html)).containsExactly("success image-added", "warning unsaved");
        assertThat(html).contains(linked, "Remove the link");
        assertThat(stored().images()).hasSize(1);
        assertThat(stored().variants().get("en").text()).isEqualTo("SYN-ED text.");
        assertThat(toasts(answer(text(form("/save"), "SYN-ED Mission", "SYN-ED teaser.", linked), 422)))
                .as("nothing is stored").isEmpty();
    }

    @Test
    void anOutdatedPageStoresNoFramingAndNoImage() throws Exception {
        UUID image = upload();
        var framing = images.findDetails(image).orElseThrow().getFraming();
        shown = SeenArticle.of(stored());
        articles.save(stored().noticed(SourceNotice.SOURCE_CHANGED, Instant.now()));
        MockMultipartHttpServletRequestBuilder release = unchanged("/release");
        release.file(file(PNG)).param("framing-" + image + "Mode", "FOCAL_POINT")
                .param("framing-" + image + "FocalX", "12.5");

        String html = answer(release, 409);

        assertThat(toasts(html)).isEmpty();
        assertThat(html).contains("Nothing was saved.");
        assertThat(stored().images()).containsExactly(image);
        assertThat(images.findDetails(image).orElseThrow().getFraming()).isEqualTo(framing);
        MockMultipartHttpServletRequestBuilder inline = form("/images/inline");
        inline.file(file(PNG));
        assertThat(answer(inline, 409)).contains("so the image was not added");
    }

    /** A form that was open during a pseudonymisation does not write the erased name back (ADR-041). */
    @Test
    void anOpenFormWritesNoErasedNameBack() throws Exception {
        Article hero = new EditorNewsData(sources, articles).draft(SourceKind.OPERATIVE, "SYN-ED Hero");
        consent(hero, true);
        String naming = "SYN-ED Hero of the open form " + link(hero);
        redirected(text(form("/save"), "SYN-ED Mission", "SYN-ED teaser.", naming), "en");
        shown = SeenArticle.of(stored());
        var record = sources.find(hero.source()).orElseThrow();
        events.ingest(record.source().toBuilder().version(9).newsConsent(false).pseudonymized(true).deleted(Instant.now())
                .build());
        shown = null;
        redirected(text(form("/save"), "SYN-ED Mission", "SYN-ED teaser.", "SYN-ED clean."), "en");
        shown = new SeenArticle(ArticleState.IN_EDIT, null);

        for (String action : new String[] {"/save", "/release"}) {
            assertThat(answer(text(form(action), "SYN-ED Mission", "SYN-ED teaser.", naming), 409)).contains("SYN-ED clean.");
        }

        assertThat(stored().variants().get("en").text()).isEqualTo("SYN-ED clean.");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cen_article_variant_aud WHERE text LIKE ?", Integer.class,
                "%Hero of the open form%")).isZero();
    }

    @Test
    void aCancelledDeletionIsAHint() throws Exception {
        MockMultipartHttpServletRequestBuilder cancelled = unchanged("/delete-variant");
        cancelled.param("deletion", "cancel");

        assertThat(toasts(answer(cancelled, 200))).containsExactly("info variant-kept");
        assertThat(toasts(answer(deletion("en", "cancel"), 200))).containsExactly("warning variant-kept");
    }

    // Links

    @Test
    void theLinkPickerFindsReceivedObjectsAndChecksCodexAddresses() throws Exception {
        new EditorNewsData(sources, articles).source(SourceKind.DECISION_POINT, "SYN-ED [Point] <b>");

        assertThat(page("/editor/links?q=syn-ed [p")).contains("Matches: 1.", "Insert link to SYN-ED [Point] &lt;b",
                "data-cen-insert-markdown=\"[SYN-ED \\[Point\\] ", "(https://dcis.example.org/history/")
                .doesNotContain("<b>");
        assertThat(page("/editor/links?q=no-such-name")).contains("Matches: 0.").doesNotContain("<ul");

        assertThat(page("/editor/codex-link?url=https://codex.example.org/spells/x&text=SYN"))
                .isEqualTo("[SYN](https://codex.example.org/spells/x)");
        String refused = mvc.perform(get("/editor/codex-link").param("url", "https://example.org/x").with(EDITOR)
                .header("Accept-Language", "de")).andExpect(status().is(422)).andReturn().getResponse()
                .getContentAsString();
        assertThat(refused).isEqualTo("Das ist keine Adresse des Torg Codex.");
    }

    @Test
    void manyMatchesAreLimited() throws Exception {
        EditorNewsData data = new EditorNewsData(sources, articles);
        for (int number = 0; number <= EditorViews.MAX_LINKS; number++) {
            data.source(SourceKind.MISSION, "SYN-ED Many " + number);
        }

        String html = page("/editor/links?q=many");

        assertThat(html).contains("The first 20 matches.");
        assertThat(count(html, "<li>")).isEqualTo(EditorViews.MAX_LINKS);
    }

    @Test
    void theLinksWorkWithoutJavaScriptAndKeepTheText() throws Exception {
        MockMultipartHttpServletRequestBuilder valid = unsaved("/links");
        valid.param("linkQuery", "syn-ed mission").param("codexUrl", "https://codex.example.org/a")
                .param("codexText", "SYN codex");
        assertThat(answer(valid, 200)).contains(UNSAVED, "Matches: 1.", "[SYN codex](https://codex.example.org/a)",
                "value=\"syn-ed mission\"");
        MockMultipartHttpServletRequestBuilder invalid = unsaved("/links");
        invalid.param("codexUrl", "https://example.org/a");
        assertThat(answer(invalid, 422)).contains(UNSAVED, "This is no address of the Torg Codex.",
                "id=\"f-codex-url-error\"");
        assertThat(answer(unsaved("/links"), 200)).contains(UNSAVED).doesNotContain("id=\"cen-error-summary\"");
    }

    // Preview

    @Test
    void thePreviewEqualsThePublicPageAfterTheRelease() throws Exception {
        UUID image = upload();
        String text = "**SYN** <script>alert(1)</script> ![map](image:" + image + ")";
        String preview = answer(framed(text(form("/preview"), "SYN-ED New", "SYN *new*", text), image), 200);
        assertThat(stored().version()).isEqualTo(1);
        assertThat(preview).contains("Preview of the unsaved text.", "Preview: SYN-ED New", "noindex",
                "/editor/articles/" + draft.id() + "?language=en&amp;lang=de").doesNotContain("<script>alert");

        redirected(framed(text(form("/release"), "SYN-ED New", "SYN *new*", text), image), "en");

        assertThat(article(preview, "cen-article ")).isEqualTo(article(page("/news/" + draft.id()), "cen-article "));
        assertThat(article(preview, "cen-teaser cen-teaser-compact"))
                .isEqualTo(article(page("/category/mission?faction=synthetic-faction"), "cen-teaser cen-teaser-compact"));
        // the latest release is the lead article of the main page
        assertThat(article(preview, "cen-teaser cen-teaser-lead"))
                .isEqualTo(article(page("/?faction=synthetic-faction"), "cen-teaser cen-teaser-lead"));
        assertThat(count(preview, "class=\"cen-teaser cen-teaser-(lead|row|compact)\"")).isEqualTo(3);
    }

    private static MockMultipartHttpServletRequestBuilder framed(final MockMultipartHttpServletRequestBuilder form,
                                                                 final UUID image) {
        form.param("titleImage", image.toString()).param("titleImageAlt", "SYN-ED alt")
                .param("framing-" + image + "Mode", "FOCAL_POINT").param("framing-" + image + "FocalY", "100");
        return form;
    }

    private static String article(final String html, final String cssClass) {
        Matcher matcher = Pattern.compile("<article class=\"" + cssClass + ".*?</article>", Pattern.DOTALL)
                .matcher(html);
        assertThat(matcher.find()).as(cssClass).isTrue();
        // the preview and the release happen at different seconds
        return matcher.group().replaceAll("\\s+", " ").replaceAll("datetime=\"[^\"]+\"", "datetime");
    }

    // The pseudonymisation of an operative

    @Test
    void theNoticeAboutARemovedPersonIsFoundInTheWorkListAndAtAConflict() throws Exception {
        String notice = "The data of a person was removed in the DCIS. Check the title and the text in every language";
        articles.save(draft.regenerated(new ArticleVariant("en", "SYN-ED Pseudonym", "SYN-ED", "SYN-ED"), Instant.now())
                .noticed(SourceNotice.SOURCE_PSEUDONYMIZED, Instant.now()));

        assertThat(page("/editor?notice=true")).contains("SYN-ED Pseudonym", notice);
        assertThat(page("/editor/articles/" + draft.id())).contains(notice, "Acknowledge the notice");
        // an editor who had the former draft open keeps the text and reads the notice beside it
        shown = SeenArticle.of(draft);
        assertThat(answer(unsaved("/save"), 409)).contains(UNSAVED, notice, "SYN-ED Pseudonym");
        assertThat(stored().variants().get("en").title()).isEqualTo("SYN-ED Pseudonym");
    }

    // The consent for operatives (operative-consent.feature)

    private static String link(final Article operative) {
        return "[x](https://dcis.example.org/operative/" + operative.source().id() + ")";
    }

    private void consent(final Article operative, final boolean granted) {
        var record = sources.find(operative.source()).orElseThrow();
        sources.save(new de.paladinsinn.torg.cen.domain.SourceRecord(record.source().toBuilder()
                .newsConsent(granted).name("SYN-ED Hero").build(), record.received()));
    }

    @Test
    void anArticleIsReleasedOnlyWithTheConsentAndThePageNamesTheReason() throws Exception {
        Article hero = new EditorNewsData(sources, articles).draft(SourceKind.OPERATIVE, "SYN-ED Hero");
        String address = "https://dcis.example.org/operative/" + hero.source().id();
        assertThat(page("/editor/articles/" + hero.id())).contains("No; the article cannot be released",
                "id=\"cen-consent-hint\"", "Name an operative only with the consent of its handler.");

        String refused = answer(text(form("/release"), "SYN-ED Mission", "SYN-ED teaser.", link(hero)), 422);
        assertThat(refused).contains("Remove the link " + address, "href=\"#f-text\"");
        assertThat(stored().state()).as("the text is stored, the article is not released")
                .isEqualTo(ArticleState.IN_EDIT);
        articles.save(stored().withVariant(new ArticleVariant("de", "SYN", "SYN", link(hero)), Instant.now()));
        String otherLanguage = answer(unchanged("/release"), 422);
        assertThat(otherLanguage).contains("Remove the link " + address, "href=\"#cen-article-state\"");

        Article mission = draft;
        draft = hero;
        assertThat(answer(unchanged("/release"), 422)).contains("the handler of the operative does not consent");
        consent(hero, true);
        assertThat(page("/editor/articles/" + hero.id())).contains("Consent of the handler", "<dd>Yes</dd>");
        redirected(unchanged("/release"), "en");
        draft = mission;
        redirected(unchanged("/release"), "en");

        consent(hero, false);
        // The German text links to the operative already, so the released article may name it in English as well.
        redirected(text(form("/save"), "SYN-ED Mission", "SYN-ED teaser.", link(hero)), "en");
    }

    @Test
    void aReleasedArticleKeepsItsPublicTextIfANewLinkHasNoConsent() throws Exception {
        Article hero = new EditorNewsData(sources, articles).draft(SourceKind.OPERATIVE, "SYN-ED Hero");
        redirected(unchanged("/release"), "en");
        String refused = answer(text(form("/save"), "SYN-ED Mission", "SYN-ED teaser.",
                UNSAVED + link(hero)), 422);
        assertThat(refused).as("the form keeps the text").contains(UNSAVED, "href=\"#f-text\"");
        assertThat(stored().variants().get("en").text()).isEqualTo("SYN-ED text.");
        articles.save(stored().noticed(SourceNotice.SOURCE_CONSENT_ENDED, Instant.now()));
        assertThat(page("/editor/articles/" + draft.id()))
                .contains("The handler of an operative no longer consents to its naming.");
    }
}
