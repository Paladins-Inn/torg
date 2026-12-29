/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.domain.Article;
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
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The model of the editing page for the cases that the synthetic articles of the web tests do not have (ADR-065): an
 * operative with XP, an article without English variant, and an application without the image import.
 */
class EditorViewsTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");

    /** A parallel change after a stored part of the same click: the page does not claim that nothing was saved. */
    @Test
    void aConflictBesideAStoredPartSaysSo() {
        Article article = Article.draft(new UUID(0, 2), "synthetic-faction", new SourceRef(SourceKind.MISSION, new UUID(0, 1)),
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW);
        CenFrame page = new CenFrame(WebTestTexts.texts().forLocale(Locale.UK), "", "SYN", "synthetic-faction",
                List.of(), List.of(), null, null, null);
        EditorViews views = new EditorViews(mock(ArticleEditorQuery.class), mock(EditorImages.class), mock(UserTime.class));

        EditArticlePage model = views.article(new EditorCaller(null, true, Set.of()),
                new EditorFrame(page, "_csrf", "syn", "/editor"), new EditorArticleView(article, null, "https://dcis.example.org/"),
                EditorViews.Rendering.conflict(ArticleForm.of(article, "en")).withResult(true), "");

        assertThat(model.conflict()).startsWith("Only the part that the other messages name was saved.");
    }

    @Test
    void anOperativeWithoutEnglishTextShowsItsFactsAndNoAddressInput() {
        SourceRef ref = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 1));
        Article article = Article.draft(new UUID(0, 2), "synthetic-faction", ref,
                new ArticleVariant("de", "SYN", "SYN", "SYN"), NOW).toBuilder()
                .variants(Map.of("de", new ArticleVariant("de", "SYN", "SYN", "SYN"))).build();
        SourceObject source = SourceObject.builder().ref(ref).name(" ").newsConsent(true).xp(7).outcome("GOOD").build();
        CenFrame page = new CenFrame(WebTestTexts.texts().forLocale(Locale.UK), "/cen", "SYN", "synthetic-faction",
                List.of(), List.of(), null, null, null);
        EditorViews views = new EditorViews(mock(ArticleEditorQuery.class), mock(EditorImages.class),
                mock(UserTime.class));

        EditArticlePage model = views.article(new EditorCaller(null, true, Set.of()),
                new EditorFrame(page, "_csrf", "syn", "/cen/editor"),
                new EditorArticleView(article, source, "https://dcis.example.org/operative/1"),
                EditorViews.Rendering.of(ArticleForm.of(article, "fr"), List.of()), "");

        assertThat(model.source().facts()).extracting(EditArticlePage.Fact::name, EditArticlePage.Fact::value)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Kind", "Operative"),
                        org.assertj.core.groups.Tuple.tuple("Consent of the handler", "Yes"),
                        org.assertj.core.groups.Tuple.tuple("Outcome", "GOOD"),
                        org.assertj.core.groups.Tuple.tuple("XP", "7"));
        assertThat(model.original()).isNull();
        assertThat(model.newImage().hasUrl()).isFalse();
        assertThat(model.path()).isEqualTo("/cen/editor/articles/" + article.id());
        assertThat(model.languages()).extracting(EditArticlePage.LanguageTab::status)
                .containsExactly("not yet written", "complete", "not yet written", "not yet written");
    }
}
