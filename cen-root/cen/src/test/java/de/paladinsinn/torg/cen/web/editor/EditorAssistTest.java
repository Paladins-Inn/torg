/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleAssistant;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.AssistRefusedException;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The AI functions of the editing page (ADR-071): the formulation into the unsaved English form with the question before
 * unsaved text is replaced, and the switch of the AI label. The AI service is a mock; a formulation is never stored
 * without a button of the editor. The translations of the language tabs are in {@link EditorLanguageTabsTest}.
 */
class EditorAssistTest {
    private static final UUID ID = new UUID(0, 1);
    private static final Article ARTICLE = Article.draft(ID, "synthetic-faction",
            new SourceRef(SourceKind.MISSION, new UUID(0, 2)), new ArticleVariant("en", "SYN", "SYN", "SYN"),
            Instant.parse("2026-12-31T12:00:00Z")).toBuilder()
            .variants(Map.of("en", new ArticleVariant("en", "SYN", "SYN", "SYN"),
                    "de", new ArticleVariant("de", "SYN Titel", "", "")))
            .build();
    private static final TestingAuthenticationToken EDITOR = new TestingAuthenticationToken("syn", "",
            "ROLE_EDITOR");

    private final ArticleEditorQuery query = mock(ArticleEditorQuery.class);
    private final ArticleEditorCommand command = mock(ArticleEditorCommand.class);
    private final EditorViews views = mock(EditorViews.class);
    private final CenFrames frames = mock(CenFrames.class);
    private final ArticleAssistant ai = mock(ArticleAssistant.class);
    private EditorArticleController controller;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        controller = new EditorArticleController(query, command,
                new EditorCallerFactory(new FactionCatalogue(List.of("delphi-council", "synthetic-faction"))),
                mock(EditorImages.class), views, mock(NewsViews.class), frames);
        CenFrame frame = new CenFrame(WebTestTexts.texts().forLocale(Locale.UK), "", null, "synthetic-faction",
                List.of(), List.of(), null, null, null);
        when(frames.frame(any(), any(), any(), any(), any(), any())).thenReturn(frame);
        when(frames.frame(any(), any(), any(), any())).thenReturn(frame);
        when(views.assistant()).thenReturn(Optional.of(ai));
        request = new MockHttpServletRequest();
        request.setAttribute(org.springframework.security.web.csrf.CsrfToken.class.getName(),
                new org.springframework.security.web.csrf.DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "syn"));
        request.setParameter("state", "DRAFT");
        request.setParameter("language", "en");
        request.setParameter("title", "SYN");
        request.setParameter("teaser", "SYN");
        request.setParameter("text", "SYN");
        when(query.article(any(EditorCaller.class), eq(ID)))
                .thenReturn(Optional.of(new EditorArticleView(ARTICLE, null, "https://dcis.example.org/")));
        when(query.dcisUrl(any())).thenAnswer(call -> "https://dcis.example.org/operative/"
                + ((SourceRef) call.getArgument(0)).id());
    }

    private EditorViews.Rendering rendering() {
        ArgumentCaptor<EditorViews.Rendering> shown = ArgumentCaptor.forClass(EditorViews.Rendering.class);
        verify(views, org.mockito.Mockito.atLeastOnce()).article(any(), any(), any(), shown.capture(), any());
        return shown.getValue();
    }

    @Test
    void theFormulationGoesIntoTheUnsavedForm() {
        when(ai.formulate(any(), eq(ID))).thenReturn(new ArticleAssistant.Formulation(
                new ArticleVariant("en", "AI Title", "AI teaser", "AI text", "", true), true));

        ModelAndView page = controller.formulate(ID, "", EDITOR, request, Locale.UK);

        assertThat(page.getStatus()).isEqualTo(HttpStatus.OK);
        ArticleForm form = rendering().form();
        assertThat(form.title()).isEqualTo("AI Title");
        assertThat(form.text()).isEqualTo("AI text");
        assertThat(form.aiAssisted()).isTrue();
        verify(command, never()).saveContent(any(), any(), any(), any(), any());
    }

    @Test
    void theFormulationAsksBeforeItReplacesUnsavedText() {
        request.setParameter("text", "SYN unsaved");

        assertThat(controller.formulate(ID, "", EDITOR, request, Locale.UK).getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(rendering().formulationAsked()).isTrue();
        verify(ai, never()).formulate(any(), any());

        assertThat(controller.formulate(ID, "cancel", EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.OK);
        assertThat(rendering().form().text()).isEqualTo("SYN unsaved");
        verify(ai, never()).formulate(any(), any());

        when(ai.formulate(any(), eq(ID))).thenReturn(new ArticleAssistant.Formulation(
                new ArticleVariant("en", "AI", "AI", "AI", "", true), false));
        controller.formulate(ID, "confirm", EDITOR, request, Locale.UK);
        assertThat(rendering().form().text()).isEqualTo("AI");
    }

    @Test
    void aRefusedFormulationNamesTheOperativesWithoutConsent() {
        SourceRef operative = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 9));
        when(ai.formulate(any(), eq(ID))).thenThrow(new AssistRefusedException(AssistRefusedException.CONSENT,
                Set.of(operative)), new AssistRefusedException("timeout"));

        assertThat(controller.formulate(ID, "", EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(rendering().errors()).extracting(FieldError::text).singleElement().asString()
                .contains("https://dcis.example.org/operative/" + operative.id());
        controller.formulate(ID, "", EDITOR, request, Locale.UK);
        assertThat(rendering().errors()).extracting(FieldError::text)
                .containsExactly("The AI service did not answer in time. Try again later.");
    }

    @Test
    void onlyAnEnglishFormIsFormulatedAndOnlyWithAnAiService() {
        request.setParameter("language", "de");
        assertThatThrownBy(() -> controller.formulate(ID, "", EDITOR, request, Locale.UK))
                .isInstanceOf(ResponseStatusException.class);
        when(views.assistant()).thenReturn(Optional.empty());
        request.setParameter("language", "en");
        assertThatThrownBy(() -> controller.formulate(ID, "", EDITOR, request, Locale.UK))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void theSwitchOfTheLabelIsSavedOnlyWhenItChanged() {
        when(command.saveContent(any(), any(), any(), any(), any())).thenReturn(ARTICLE);
        when(command.setAiLabelHidden(any(), any(), any(), eq(true))).thenReturn(ARTICLE.withAiLabelHidden(true));

        controller.save(ID, EDITOR, request, Locale.UK);
        verify(command, never()).setAiLabelHidden(any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean());

        request.setParameter("aiLabel", "present");
        request.setParameter("aiLabelShown", "true");
        controller.save(ID, EDITOR, request, Locale.UK);
        verify(command, never()).setAiLabelHidden(any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean());

        request.removeParameter("aiLabelShown");
        assertThat(controller.save(ID, EDITOR, request, Locale.UK).getViewName()).startsWith("redirect:");
        verify(command).setAiLabelHidden(any(), eq(ID), any(), eq(true));
    }
}
