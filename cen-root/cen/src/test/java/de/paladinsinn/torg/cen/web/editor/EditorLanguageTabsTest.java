/*
 * Copyright (c) 2027 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleAssistant;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.ArticleTranslator;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.cen.web.CenFrame;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.cen.web.NewsViews;
import de.paladinsinn.torg.cen.web.WebTestTexts;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.content.message.UserToasts;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockMultipartHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The language tabs of the editing page (ADR-071): a tab shows its language and proposes translations for its empty
 * fields, the button for all languages does the same for every language, and nothing is saved until the editor saves.
 * The deletion of the article starts on the editing page. All data is synthetic.
 */
class EditorLanguageTabsTest {
    private static final UUID ID = new UUID(0, 1);
    private static final Instant NOW = Instant.parse("2027-01-01T12:00:00Z");
    private static final ArticleVariant EN = new ArticleVariant("en", "SYN", "SYN", "SYN");
    private static final Article ARTICLE = Article.draft(ID, "synthetic-faction",
            new SourceRef(SourceKind.MISSION, new UUID(0, 2)), EN, NOW);
    private static final ArticleVariant GERMAN = new ArticleVariant("de", "KI", "KI", "KI", "", true);
    private static final ArticleVariant FRENCH = new ArticleVariant("fr", "IA", "IA", "IA", "", true);
    private static final TestingAuthenticationToken EDITOR = new TestingAuthenticationToken("syn", "",
            "ROLE_EDITOR");

    private final ArticleEditorQuery query = mock(ArticleEditorQuery.class);
    private final ArticleEditorCommand command = mock(ArticleEditorCommand.class);
    private final ArticleTranslator translator = mock(ArticleTranslator.class);
    private final EditorViews views = mock(EditorViews.class);
    private final CenFrames frames = mock(CenFrames.class);
    private EditorArticleController controller;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        controller = new EditorArticleController(query, command,
                new EditorCallerFactory(new FactionCatalogue(List.of("delphi-council", "synthetic-faction"))),
                mock(EditorImages.class), views, mock(NewsViews.class), frames);
        controller.setTranslator(translator);
        CenFrame frame = new CenFrame(WebTestTexts.texts().forLocale(Locale.UK), "", null, "synthetic-faction",
                List.of(), List.of(), null, null, null);
        when(frames.frame(any(), any(), any(), any(), any(), any())).thenReturn(frame);
        when(views.assistant()).thenReturn(Optional.of(mock(ArticleAssistant.class)));
        request = new MockHttpServletRequest();
        request.setAttribute(org.springframework.security.web.csrf.CsrfToken.class.getName(),
                new org.springframework.security.web.csrf.DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "syn"));
        form("en", "SYN");
        stored(ARTICLE);
        when(query.dcisUrl(any())).thenReturn("https://dcis.example.org/operative/SYN");
    }

    private void stored(final Article article) {
        when(query.article(any(EditorCaller.class), eq(ID)))
                .thenReturn(Optional.of(new EditorArticleView(article, null, "https://dcis.example.org/")));
    }

    private void form(final String language, final String content) {
        request.setParameter("state", "DRAFT");
        request.setParameter("language", language);
        request.setParameter("title", content);
        request.setParameter("teaser", content);
        request.setParameter("text", content);
    }

    private void drafts(final ArticleVariant... variants) {
        ArticleForm form = ArticleForm.of(ARTICLE, "en");
        for (ArticleVariant variant : variants) {
            form = form.with(variant);
        }
        request.setParameter(ArticleForm.DRAFTS, form.draftsJson());
    }

    private void proposes(final ArticleVariant... variants) {
        when(translator.translate(any(), eq(ID), any(), anyList())).thenReturn(
                new ArticleTranslator.TranslationRun(List.of(variants), Map.of(), Set.of(), Set.of()));
    }

    private EditorViews.Rendering rendering() {
        ArgumentCaptor<EditorViews.Rendering> shown = ArgumentCaptor.forClass(EditorViews.Rendering.class);
        verify(views, atLeastOnce()).article(any(), any(), any(), shown.capture(), any());
        return shown.getValue();
    }

    @Test
    void aTabShowsTheProposedTranslationAndSavesNothing() {
        proposes(GERMAN);

        ModelAndView page = controller.showLanguage(ID, "de", EDITOR, request, Locale.UK);

        assertThat(page.getStatus()).isEqualTo(HttpStatus.OK);
        EditorViews.Rendering shown = rendering();
        assertThat(shown.form().language()).isEqualTo("de");
        assertThat(shown.form().variant()).isEqualTo(GERMAN);
        assertThat(shown.form().drafts()).isEmpty();
        assertThat(shown.labelShown()).isTrue();
        verify(translator).translate(any(), eq(ID), eq(EN), eq(List.of(new ArticleVariant("de", "", "", ""))));
        verifyNoInteractions(command);
    }

    @Test
    void aTabKeepsUnsavedTextInTheFormAndTranslatesIt() {
        form("en", "SYN unsaved");
        proposes();

        controller.showLanguage(ID, "fr", EDITOR, request, Locale.UK);

        ArticleVariant unsaved = new ArticleVariant("en", "SYN unsaved", "SYN unsaved", "SYN unsaved");
        verify(translator).translate(any(), eq(ID), eq(unsaved), anyList());
        assertThat(rendering().form().drafts().get("en").title()).isEqualTo("SYN unsaved");
        verifyNoInteractions(command);
    }

    @Test
    void aTabShowsItsDraftAgain() {
        drafts(GERMAN);
        proposes();

        controller.showLanguage(ID, "de", EDITOR, request, Locale.UK);

        verify(translator).translate(any(), eq(ID), eq(EN), eq(List.of(GERMAN)));
        assertThat(rendering().form().variant()).isEqualTo(GERMAN);
        assertThat(rendering().labelShown()).isNull();
    }

    @Test
    void lookingAtAnotherLanguageWithoutAChangeRedirects() {
        proposes();

        assertThat(controller.showLanguage(ID, "de", EDITOR, request, Locale.UK).getViewName())
                .isEqualTo("redirect:/editor/articles/" + ID + "?language=de");
        assertThat(controller.translateAll(ID, EDITOR, request, Locale.UK).getViewName())
                .isEqualTo("redirect:/editor/articles/" + ID + "?language=en");
    }

    @Test
    void allLanguagesGetTheirProposalsAndTheShownTabStays() {
        proposes(GERMAN, FRENCH);

        controller.translateAll(ID, EDITOR, request, Locale.UK);

        EditorViews.Rendering shown = rendering();
        assertThat(shown.form().language()).isEqualTo("en");
        assertThat(shown.form().drafts()).containsOnlyKeys("de", "fr");
        verify(translator).translate(any(), eq(ID), eq(EN), eq(List.of(new ArticleVariant("de", "", "", ""),
                new ArticleVariant("fr", "", "", ""), new ArticleVariant("es", "", "", ""))));
        verifyNoInteractions(command);
    }

    @Test
    void savingStoresEveryUnsavedLanguageAsOneChange() {
        drafts(GERMAN, FRENCH);
        when(command.saveContents(any(), any(), any(), anyList(), any())).thenReturn(ARTICLE);

        ModelAndView page = controller.save(ID, EDITOR, request, Locale.UK);

        assertThat(page.getViewName()).isEqualTo("redirect:/editor/articles/" + ID + "?language=en");
        verify(command).saveContents(any(), eq(ID), any(), eq(List.of(GERMAN, FRENCH, EN)), eq(null));
        verify(command, never()).saveContent(any(), any(), any(), any(), any());
    }

    @Test
    void aTabWithoutTextCreatesNoLanguageVersion() {
        form("es", "");
        drafts(GERMAN);
        when(command.saveContents(any(), any(), any(), anyList(), any())).thenReturn(ARTICLE);

        controller.save(ID, EDITOR, request, Locale.UK);

        verify(command).saveContents(any(), eq(ID), any(), eq(List.of(GERMAN)), eq(null));
    }

    @Test
    void releasingAnUnchangedTextStillStoresTheDrafts() {
        drafts(GERMAN);
        when(command.saveContents(any(), any(), any(), anyList(), any())).thenReturn(ARTICLE);

        controller.release(ID, EDITOR, request, Locale.UK);

        verify(command).saveContents(any(), eq(ID), any(), eq(List.of(GERMAN)), eq(null));
        verify(command).release(any(), eq(ID), any());
    }

    @Test
    void aTooLongDraftIsRefusedWithItsLanguage() {
        String json = "{\"de\":{\"title\":\"" + "x".repeat(201) + "\",\"teaser\":\"\",\"text\":\"\","
                + "\"titleImageAlt\":\"\",\"aiAssisted\":false}}";
        request.setParameter(ArticleForm.DRAFTS, json);

        assertThat(controller.save(ID, EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(rendering().errors()).extracting(FieldError::text).first().asString().startsWith("Deutsch: ");
        assertThat(controller.showLanguage(ID, "de", EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(controller.translateAll(ID, EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(rendering().form().language()).isEqualTo("en");
        verifyNoInteractions(command, translator);
    }

    @Test
    void failuresAndMissingConsentsShowTheTabWithWhatWasProposed() {
        when(translator.translate(any(), eq(ID), any(), anyList())).thenReturn(new ArticleTranslator.TranslationRun(
                List.of(GERMAN), Map.of("fr", "timeout", "es", "unavailable"),
                Set.of(new SourceRef(SourceKind.OPERATIVE, new UUID(0, 9))), Set.of("de")));

        ModelAndView page = controller.showLanguage(ID, "de", EDITOR, request, Locale.UK);

        assertThat(page.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        EditorViews.Rendering shown = rendering();
        assertThat(shown.form().variant()).isEqualTo(GERMAN);
        assertThat(shown.errors()).extracting(FieldError::text).hasSize(3)
                .first().asString().startsWith("Français: ");
        assertThat(shown.errors()).extracting(FieldError::text).last().asString()
                .contains("https://dcis.example.org/operative/SYN");
    }

    @Test
    void aChosenImageIsNeitherAddedNorForgottenByATab() {
        request.setParameter(EditorImages.URL, "https://images.example.org/syn.png");
        proposes();

        assertThat(controller.showLanguage(ID, "de", EDITOR, request, Locale.UK).getStatus()).isEqualTo(HttpStatus.OK);
        verifyNoInteractions(command);
    }

    @Test
    void aNewLanguageWithTextIsSavedWithTheDrafts() {
        form("fr", "SYN");
        drafts(GERMAN);
        when(command.saveContents(any(), any(), any(), anyList(), any())).thenReturn(ARTICLE);

        controller.save(ID, EDITOR, request, Locale.UK);

        verify(command).saveContents(any(), eq(ID), any(),
                eq(List.of(GERMAN, new ArticleVariant("fr", "SYN", "SYN", "SYN"))), eq(null));
    }

    @Test
    void aChosenImageFileIsNamedAsNotAdded() {
        MockMultipartHttpServletRequest chosen = new MockMultipartHttpServletRequest();
        chosen.addFile(new MockMultipartFile(EditorImages.FILE, "syn.png", "image/png", new byte[] {1}));
        request.getParameterMap().forEach(chosen::setParameter);
        chosen.setAttribute(org.springframework.security.web.csrf.CsrfToken.class.getName(),
                request.getAttribute(org.springframework.security.web.csrf.CsrfToken.class.getName()));
        proposes();
        WebApplicationContext application = applicationWithMessages(chosen);

        assertThat(controller.showLanguage(ID, "de", EDITOR, chosen, Locale.UK).getStatus()).isEqualTo(HttpStatus.OK);

        verify(application).publishEvent((Object) UserToastRequested.of(UserToastRequested.Severity.WARNING,
                EditorArticleController.IMAGE_NOT_ADDED));
        verifyNoInteractions(command);
    }

    /** The context of the application that receives the messages of a request (ADR-024). */
    @SuppressWarnings("unchecked")
    private static WebApplicationContext applicationWithMessages(final MockHttpServletRequest sent) {
        WebApplicationContext application = mock(WebApplicationContext.class);
        ObjectProvider<UserToasts> provider = mock(ObjectProvider.class);
        when(application.getBeanProvider(UserToasts.class)).thenReturn(provider);
        when(provider.getIfAvailable()).thenReturn(new UserToasts(List.of(), Clock.systemUTC()));
        sent.getServletContext().setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE,
                application);
        return application;
    }

    @Test
    void theSwitchOfTheLabelIsKeptByATabAndStoredBySaving() {
        Article hidden = ARTICLE.withAiLabelHidden(true);
        stored(hidden);
        request.setParameter("aiLabel", "present");
        request.setParameter("aiLabelShown", "true");
        proposes();

        controller.showLanguage(ID, "de", EDITOR, request, Locale.UK);

        assertThat(rendering().labelShown()).isTrue();
        verifyNoInteractions(command);

        when(command.saveContent(any(), any(), any(), any(), any())).thenReturn(hidden);
        when(command.setAiLabelHidden(any(), any(), any(), eq(false))).thenReturn(ARTICLE);
        controller.save(ID, EDITOR, request, Locale.UK);
        verify(command).setAiLabelHidden(any(), eq(ID), any(), eq(false));
    }

    @Test
    void withoutAnAiServiceATabOnlyShowsItsLanguage() {
        when(views.assistant()).thenReturn(Optional.empty());

        assertThat(controller.showLanguage(ID, "de", EDITOR, request, Locale.UK).getViewName())
                .isEqualTo("redirect:/editor/articles/" + ID + "?language=de");
        verifyNoInteractions(translator);
        assertThatThrownBy(() -> controller.translateAll(ID, EDITOR, request, Locale.UK))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> controller.showLanguage(ID, "xx", EDITOR, request, Locale.UK))
                .isInstanceOf(ResponseStatusException.class);
    }

    private static EditArticlePage page(final Article article, final EditorViews.Rendering rendering) {
        EditorViews real = new EditorViews(mock(ArticleEditorQuery.class), mock(EditorImages.class),
                mock(UserTime.class));
        CenFrame frame = new CenFrame(WebTestTexts.texts().forLocale(Locale.UK), "/cen", "SYN", "synthetic-faction",
                List.of(), List.of(), null, null, null);
        return real.article(new EditorCaller(null, true, Set.of()), new EditorFrame(frame, "_csrf", "syn",
                "/cen/editor"), new EditorArticleView(article, null, "https://dcis.example.org/"), rendering, "");
    }

    @Test
    void thePageMarksTheUnsavedLanguagesAndShowsTheSwitchForTheirAiText() {
        EditArticlePage page = page(ARTICLE,
                EditorViews.Rendering.of(ArticleForm.of(ARTICLE, "en").with(GERMAN), List.of()));

        assertThat(page.languages()).extracting(EditArticlePage.LanguageTab::status)
                .containsExactly("complete", "not saved", "not yet written", "not yet written");
        assertThat(page.unsaved()).isTrue();
        assertThat(page.assist().labelSwitch()).isTrue();
        assertThat(page.assist().labelShown()).isTrue();

        EditArticlePage untouched = page(ARTICLE.withAiLabelHidden(true),
                EditorViews.Rendering.of(ArticleForm.of(ARTICLE, "en"), List.of()));
        assertThat(untouched.unsaved()).isFalse();
        assertThat(untouched.assist().labelSwitch()).isFalse();
        assertThat(untouched.assist().labelShown()).isFalse();

        // The switch as the editor sent it wins over the stored state.
        assertThat(page(ARTICLE.withAiLabelHidden(true), EditorViews.Rendering.of(ArticleForm.of(ARTICLE, "en"),
                List.of()).withLabel(Boolean.TRUE)).assist().labelShown()).isTrue();
    }

    @Test
    void theDeletionOfTheArticleLeadsBackToItsTabOfTheWorkList() {
        assertThat(page(ARTICLE, EditorViews.Rendering.of(ArticleForm.of(ARTICLE, "en"), List.of())).deleteHref())
                .isEqualTo("/cen/editor/delete?article=" + ID);
        Article released = ARTICLE.release(NOW);
        assertThat(page(released, EditorViews.Rendering.of(ArticleForm.of(released, "en"), List.of())).deleteHref())
                .isEqualTo("/cen/editor/delete?tab=published&article=" + ID);
    }
}
