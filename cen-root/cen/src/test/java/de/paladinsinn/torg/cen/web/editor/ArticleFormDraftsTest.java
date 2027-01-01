/*
 * Copyright (c) 2027 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The unsaved texts of the other languages travel with the form of the editing page (ADR-071). All data is synthetic. */
class ArticleFormDraftsTest {
    private static final Instant NOW = Instant.parse("2027-01-01T12:00:00Z");
    private static final Article ARTICLE = Article.draft(new UUID(0, 1), "synthetic-faction",
                    new SourceRef(SourceKind.MISSION, new UUID(0, 2)), new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW)
            .withVariant(new ArticleVariant("de", "Titel", "Anriss", "Text", "", true), NOW);

    private static ArticleForm read(final Map<String, String> parameters) {
        return ArticleForm.read(parameters::get, "en", List.of());
    }

    private static Map<String, String> english(final String text) {
        return new HashMap<>(Map.of("title", text, "teaser", text, "text", text));
    }

    @Test
    void showingAnotherLanguageKeepsTheUnsavedTextAsADraft() {
        ArticleForm form = read(english("SYN new")).shown("fr", ARTICLE);

        assertThat(form.language()).isEqualTo("fr");
        assertThat(form.title()).isEmpty();
        assertThat(form.drafts()).containsOnlyKeys("en");
        assertThat(form.drafts().get("en").title()).isEqualTo("SYN new");
        assertThat(form.unsavedLanguages(ARTICLE)).containsExactly("en");
        assertThat(form.shown("en", ARTICLE).title()).isEqualTo("SYN new");
        assertThat(form.shown("en", ARTICLE).drafts()).isEmpty();
    }

    @Test
    void anUnchangedTextBecomesNoDraft() {
        ArticleForm form = read(english("SYN")).shown("de", ARTICLE);

        assertThat(form.title()).isEqualTo("Titel");
        assertThat(form.drafts()).isEmpty();
        assertThat(form.unsavedLanguages(ARTICLE)).isEmpty();
        assertThat(form.shown("de", ARTICLE)).isEqualTo(form);
    }

    @Test
    void theAltTextAndNewAiOutputCountAsUnsaved() {
        Map<String, String> alternative = english("SYN");
        alternative.put("titleImageAlt", "SYN alt");
        Map<String, String> written = english("SYN");
        written.put(ArticleForm.AI_ASSISTED, "true");
        Map<String, String> german = Map.of("title", "Titel", "teaser", "Anriss", "text", "Text",
                ArticleForm.AI_ASSISTED, "true");

        assertThat(read(alternative).unsavedLanguages(ARTICLE)).containsExactly("en");
        assertThat(read(written).unsavedLanguages(ARTICLE)).containsExactly("en");
        // The stored German text is AI output already.
        assertThat(ArticleForm.read(german::get, "de", List.of()).unsavedLanguages(ARTICLE)).isEmpty();
    }

    @Test
    void aFormWithAnyTextIsNotBlank() {
        assertThat(read(Map.of()).isBlank()).isTrue();
        for (String field : List.of("title", "teaser", "text", "titleImageAlt")) {
            assertThat(read(Map.of(field, "SYN")).isBlank()).as(field).isFalse();
        }
    }

    @Test
    void theDraftsTravelInOneField() {
        ArticleForm sent = read(english("SYN new \"quoted\"\r\nline")).shown("de", ARTICLE);
        Map<String, String> next = new HashMap<>(Map.of("title", sent.title(), "teaser", sent.teaser(),
                "text", sent.text(), ArticleForm.DRAFTS, sent.draftsJson()));

        ArticleForm received = ArticleForm.read(next::get, "de", List.of());

        assertThat(received.drafts()).isEqualTo(sent.drafts());
        assertThat(received.drafts().get("en").text()).isEqualTo("SYN new \"quoted\"\nline");
        assertThat(received.draftVariants()).extracting(ArticleVariant::language).containsExactly("en");
        assertThat(received.unsavedLanguages(ARTICLE)).containsExactly("en");
    }

    @Test
    void draftsOfTheShownAndOfUnknownLanguagesAreLeftOutAndNonsenseIsRefused() {
        String draft = "{\"title\":\"x\",\"teaser\":\"\",\"text\":\"\",\"titleImageAlt\":\"\",\"aiAssisted\":false}";
        Map<String, String> parameters = english("SYN");
        parameters.put(ArticleForm.DRAFTS, "{\"en\":" + draft + ",\"xx\":" + draft + ",\"fr\":null}");

        assertThat(read(parameters).drafts()).isEmpty();

        parameters.put(ArticleForm.DRAFTS, "nonsense");
        assertThatThrownBy(() -> read(parameters)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void aProposalGoesIntoItsLanguage() {
        ArticleForm form = read(english("SYN"));
        ArticleVariant french = new ArticleVariant("fr", "KI", "KI", "KI", "", true);

        ArticleForm proposed = form.with(french);

        assertThat(proposed.title()).isEqualTo("SYN");
        assertThat(proposed.variantOf("fr", ARTICLE)).isEqualTo(french);
        assertThat(proposed.variantOf("de", ARTICLE)).isEqualTo(ARTICLE.variants().get("de"));
        assertThat(proposed.variantOf("es", ARTICLE)).isEqualTo(new ArticleVariant("es", "", "", ""));
        assertThat(proposed.variantOf("en", ARTICLE).title()).isEqualTo("SYN");
        assertThat(proposed.shown("fr", ARTICLE).with(new ArticleVariant("fr", "neu", "", "", "", true)).title())
                .isEqualTo("neu");
    }

    @Test
    void aDraftThatTheArticleNowHasIsDropped() {
        ArticleForm form = read(english("SYN")).with(new ArticleVariant("fr", "KI", "KI", "KI", "", true));
        Article saved = ARTICLE.withVariant(new ArticleVariant("fr", "KI", "KI", "KI", "", true), NOW);

        assertThat(form.rebased(ARTICLE).drafts()).containsOnlyKeys("fr");
        assertThat(form.rebased(saved).drafts()).isEmpty();
        assertThat(form.withoutText().drafts()).containsOnlyKeys("fr");
        assertThat(form.withProposal(new ArticleVariant("en", "a", "b", "c")).drafts()).containsOnlyKeys("fr");
    }
}
