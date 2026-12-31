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
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.cen.domain.ArticleState;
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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The AI functions of the editing page (ADR-071): the formulation into the unsaved English form with the question before
 * unsaved text is replaced, the translation of one field into one or all other languages with partial failures, the
 * decision of the editor about each translation, and the switch of the AI label. The AI service is a mock; nothing is
 * stored without a button of the editor.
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
    void aFieldIsTranslatedIntoAllOtherLanguagesAndAFailureNamesItsLanguage() {
        request.setParameter("title", "SYN unsaved title");
        request.setParameter("translate-to-title", "all");
        request.setParameter("proposal-fr-title", "SYN ancien");
        request.setParameter("proposal-es-teaser", "SYN avance");
        request.setParameter("proposal-de-teaser", "SYN Anriss");
        when(ai.translate(any(), eq(ID), eq(ArticleField.TITLE), eq("en"), eq("SYN unsaved title"), anyList()))
                .thenReturn(new ArticleAssistant.Translation(Map.of("de", "SYN Titel neu", "fr", "SYN titre"),
                        Map.of("es", "timeout"), Set.of("fr")));

        ModelAndView page = controller.translate(ID, "title", EDITOR, request, Locale.UK);

        assertThat(page.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        EditorViews.Rendering shown = rendering();
        assertThat(shown.proposals()).extracting(TranslationProposal::key, TranslationProposal::text)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("es-teaser", "SYN avance"),
                        org.assertj.core.groups.Tuple.tuple("de-teaser", "SYN Anriss"),
                        org.assertj.core.groups.Tuple.tuple("de-title", "SYN Titel neu"),
                        org.assertj.core.groups.Tuple.tuple("fr-title", "SYN titre"));
        assertThat(shown.errors()).extracting(FieldError::field, FieldError::text).containsExactly(
                org.assertj.core.groups.Tuple.tuple("f-translate-title",
                        "Español: The AI service did not answer in time. Try again later."));
        assertThat(shown.form().title()).isEqualTo("SYN unsaved title");
        verify(ai).translate(any(), eq(ID), eq(ArticleField.TITLE), eq("en"), anyString(),
                eq(List.of("en", "de", "fr", "es")));
    }

    @Test
    void aFieldIsTranslatedIntoOneLanguage() {
        request.setParameter("translate-to-teaser", "de");
        when(ai.translate(any(), eq(ID), eq(ArticleField.TEASER), eq("en"), eq("SYN"), eq(List.of("de"))))
                .thenReturn(new ArticleAssistant.Translation(Map.of(), Map.of(), Set.of()),
                        new ArticleAssistant.Translation(Map.of("de", "SYN"), Map.of(), Set.of()));

        assertThat(controller.translate(ID, "teaser", EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.OK);
        assertThat(rendering().proposals()).isEmpty();
        assertThat(controller.translate(ID, "teaser", EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.OK);
        assertThat(rendering().proposals()).hasSize(1);

        when(ai.translate(any(), eq(ID), eq(ArticleField.TEXT), any(), any(), anyList()))
                .thenThrow(new AssistRefusedException(AssistRefusedException.EMPTY));
        assertThat(controller.translate(ID, "text", EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThatThrownBy(() -> controller.translate(ID, "SYN", EDITOR, request, Locale.UK))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void aTranslationIsSavedIntoItsLanguageOnlyWithTheConfirmationToReplace() {
        request.setParameter("proposal-de-title", "SYN Titel neu");
        request.setParameter("proposal-fr-teaser", "SYN chapeau");
        Article saved = ARTICLE.toBuilder().state(ArticleState.IN_EDIT).build();
        when(command.saveVariant(any(), eq(ID), any(), any())).thenReturn(saved);

        assertThat(controller.applyTranslation(ID, "de-title", EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(rendering().proposalErrors()).containsEntry("de-title",
                "This language already has a text in this field. Confirm that the translation replaces it.");
        verify(command, never()).saveVariant(any(), any(), any(), any());

        request.setParameter("replace-de-title", "true");
        assertThat(controller.applyTranslation(ID, "de-title", EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.OK);
        verify(command).saveVariant(any(), eq(ID), eq(new SeenArticle(ArticleState.DRAFT, null)),
                eq(new ArticleVariant("de", "SYN Titel neu", "", "", "", true)));
        assertThat(rendering().proposals()).extracting(TranslationProposal::key).containsExactly("fr-teaser");

        controller.applyTranslation(ID, "fr-teaser", EDITOR, request, Locale.UK);
        verify(command).saveVariant(any(), eq(ID), any(), eq(new ArticleVariant("fr", "", "SYN chapeau", "", "",
                true)));
    }

    @Test
    void aTranslationThatIsTooLongOrRefusedIsNotSaved() {
        request.setParameter("proposal-de-title", "S".repeat(201));
        assertThat(controller.applyTranslation(ID, "de-title", EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(rendering().proposalErrors().get("de-title")).startsWith("The translation has 201 characters");

        request.setParameter("proposal-de-title", "SYN Titel");
        when(command.saveVariant(any(), eq(ID), any(), any()))
                .thenThrow(new ArticleRuleException(ArticleRuleException.STATE));
        assertThat(controller.applyTranslation(ID, "de-title", EDITOR, request, Locale.UK).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThatThrownBy(() -> controller.applyTranslation(ID, "es-text", EDITOR, request, Locale.UK))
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
