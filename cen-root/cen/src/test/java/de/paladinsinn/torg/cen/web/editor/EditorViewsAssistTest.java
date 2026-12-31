/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleAssistant;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.web.CenFrame;
import de.paladinsinn.torg.cen.web.WebTestTexts;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The AI functions of the model of the editing page (ADR-071): the data of a formulation for the English form only, the
 * target languages of a translation, the proposals with the text that they would replace, the switch of the AI label, and
 * the team of a debrief.
 */
class EditorViewsAssistTest {
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final EditorCaller EDITOR = new EditorCaller(null, true, Set.of());

    private final ArticleAssistant ai = mock(ArticleAssistant.class);

    private EditArticlePage page(final EditorViews views, final Article article, final EditorViews.Rendering rendering,
                                 final EditorArticleView view) {
        CenFrame frame = new CenFrame(WebTestTexts.texts().forLocale(Locale.UK), "", "SYN", "synthetic-faction",
                List.of(), List.of(), null, null, null);
        return views.article(EDITOR, new EditorFrame(frame, "_csrf", "syn", "/editor"),
                view == null ? new EditorArticleView(article, null, "https://dcis.example.org/") : view, rendering, "");
    }

    private static EditorViews views() {
        return new EditorViews(mock(ArticleEditorQuery.class), mock(EditorImages.class), mock(UserTime.class));
    }

    private static Article article() {
        return Article.draft(new UUID(0, 2), "synthetic-faction", new SourceRef(SourceKind.DEBRIEF, new UUID(0, 1)),
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW).toBuilder().variants(Map.of(
                "en", new ArticleVariant("en", "SYN", "SYN", "SYN"),
                "de", new ArticleVariant("de", "SYN Titel", "", "", "", true))).build();
    }

    @Test
    void theEnglishFormOffersTheFormulationWithItsData() {
        EditorViews views = views();
        views.setAssistant(ai);
        when(ai.isAvailable()).thenReturn(true);
        when(ai.formulationData(any(), any())).thenReturn(Optional.of(new ArticleAssistant.FormulationData("SYN", 2)),
                Optional.of(new ArticleAssistant.FormulationData("SYN", 0)));
        Article article = article();

        EditArticlePage.Assist assist = page(views, article, EditorViews.Rendering.of(ArticleForm.of(article, "en"),
                List.of()).withProposals(List.of(new TranslationProposal("de", ArticleField.TITLE, "SYN neu"),
                new TranslationProposal("de", ArticleField.TEASER, "SYN Anriss"),
                new TranslationProposal("de", ArticleField.TITLE_IMAGE_ALT, "SYN Titel"),
                new TranslationProposal("de", ArticleField.TITLE, "SYN Titel"),
                new TranslationProposal("fr", ArticleField.TITLE, "SYN titre")),
                Map.of("de-teaser", "SYN error")), null).assist();

        assertThat(assist.available()).isTrue();
        assertThat(assist.formulate()).isTrue();
        assertThat(assist.data()).isEqualTo("SYN");
        assertThat(assist.omitted()).isEqualTo("2 members of the team are left out: their handlers did not consent"
                + " to the AI processing.");
        assertThat(assist.targets()).extracting(EditArticlePage.Choice::value).containsExactly("de", "fr", "es", "all");
        assertThat(assist.proposals()).extracting(EditArticlePage.Proposal::label, EditArticlePage.Proposal::replaces,
                EditArticlePage.Proposal::error).containsExactly(
                org.assertj.core.groups.Tuple.tuple("Deutsch: Title", "SYN Titel", null),
                org.assertj.core.groups.Tuple.tuple("Deutsch: Teaser", null, "SYN error"),
                org.assertj.core.groups.Tuple.tuple("Deutsch: Alternative text of the title image", null, null),
                org.assertj.core.groups.Tuple.tuple("Deutsch: Title", null, null),
                org.assertj.core.groups.Tuple.tuple("Français: Title", null, null));
        assertThat(assist.labelSwitch()).isTrue();
        assertThat(assist.labelShown()).isTrue();
        assertThat(views.assistant()).contains(ai);

        assertThat(page(views, article, EditorViews.Rendering.of(ArticleForm.of(article, "en"), List.of()), null)
                .assist().omitted()).isNull();
        EditArticlePage.Assist german = page(views, article, EditorViews.Rendering.of(ArticleForm.of(article, "de"),
                List.of()), null).assist();
        assertThat(german.formulate()).isFalse();
        assertThat(german.targets()).extracting(EditArticlePage.Choice::value).containsExactly("en", "fr", "es", "all");
    }

    @Test
    void withoutAnAiServiceThePageOffersOnlyTheSwitchOfTheLabel() {
        EditorViews views = views();
        Article plain = Article.draft(new UUID(0, 3), "synthetic-faction",
                new SourceRef(SourceKind.MISSION, new UUID(0, 4)), new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW);

        EditArticlePage.Assist assist = page(views, plain, EditorViews.Rendering.of(ArticleForm.of(plain, "en"),
                List.of()), null).assist();
        assertThat(assist.available()).isFalse();
        assertThat(assist.targets()).isEmpty();
        assertThat(assist.labelSwitch()).isFalse();

        ArticleForm assisted = ArticleForm.of(plain, "en").withProposal(new ArticleVariant("en", "AI", "AI", "AI"));
        assertThat(page(views, plain.withAiLabelHidden(true), EditorViews.Rendering.of(assisted, List.of()), null)
                .assist()).satisfies(found -> {
                    assertThat(found.labelSwitch()).isTrue();
                    assertThat(found.aiAssisted()).isTrue();
                    assertThat(found.labelShown()).isFalse();
                });
        views.setAssistant(ai);
        when(ai.isAvailable()).thenReturn(false);
        assertThat(views.assistant()).isEmpty();
    }

    @Test
    void theSourceListsTheTeamWithTheirConsents() {
        Article article = article();
        SourceObject source = SourceObject.builder().ref(article.source()).name("SYN Mission").build();
        EditorArticleView view = new EditorArticleView(article, source, "https://dcis.example.org/debriefs/1", List.of(
                new EditorArticleView.TeamEntry("SYN Hero", "https://dcis.example.org/operative/1", "GOOD", "SYN", true),
                new EditorArticleView.TeamEntry(null, "https://dcis.example.org/operative/2", null, null, false)));

        assertThat(page(views(), article, EditorViews.Rendering.of(ArticleForm.of(article, "en"), List.of()), view)
                .source().team()).extracting(EditArticlePage.Member::name, EditArticlePage.Member::aiConsent)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("SYN Hero", "AI processing allowed"),
                        org.assertj.core.groups.Tuple.tuple("Unknown operative", "No AI processing"));
    }

    @Test
    void aProposalKnowsItsNamesAndTheFormReadsThem() {
        TranslationProposal proposal = new TranslationProposal("de", ArticleField.TITLE_IMAGE_ALT, "a\r\nb");

        assertThat(proposal.text()).isEqualTo("a\nb");
        assertThat(proposal.name()).isEqualTo("proposal-de-title-image-alt");
        assertThat(proposal.replaceName()).isEqualTo("replace-de-title-image-alt");
        assertThat(TranslationProposal.read(Map.of("proposal-es-text", "SYN")::get))
                .containsExactly(new TranslationProposal("es", ArticleField.TEXT, "SYN"));
        assertThat(new TranslationProposal("de", ArticleField.TEXT, null).text()).isEmpty();

        ArticleForm form = ArticleForm.read(Map.of("title", "SYN", "aiAssisted", "true")::get, "en", List.of());
        assertThat(form.aiAssisted()).isTrue();
        assertThat(form.variant().aiAssisted()).isTrue();
        assertThat(form.field(ArticleField.TITLE)).isEqualTo("SYN");
        Article article = Article.draft(new UUID(0, 5), "synthetic-faction",
                new SourceRef(SourceKind.MISSION, new UUID(0, 6)), new ArticleVariant("en", "SYN", "", ""), NOW);
        assertThat(form.matches(article)).as("AI output is unsaved").isFalse();
        assertThat(form.matches(article.withVariant(new ArticleVariant("en", "SYN", "", "", "", true), NOW))).isTrue();
        assertThat(form.rebased(article).aiAssisted()).isTrue();
        assertThat(form.withoutText().aiAssisted()).isFalse();
    }
}
