/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The form of the editing page (ADR-065): reading a request, unsaved text, and the version after another command. */
class ArticleFormTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private static final Article ARTICLE = Article.draft(new UUID(0, 9), "synthetic-faction",
            new SourceRef(SourceKind.MISSION, new UUID(0, 8)),
            new ArticleVariant("en", "SYN Title ", "SYN teaser", "SYN\ntext"), NOW).attachImage(FIRST, NOW)
            .withTitleImage(FIRST, NOW).withVariant(new ArticleVariant("en", "SYN", "SYN", "a\nb", "SYN alt"), NOW)
            .toBuilder().version(4).build();

    private static Map<String, String> parameters() {
        return new HashMap<>(Map.of("version", "4", "title", " SYN ", "teaser", "SYN", "text", "a\r\nb",
                "titleImage", FIRST.toString(), "titleImageAlt", "SYN alt"));
    }

    @Test
    void aRequestIsReadWithNormalisedLineEndsAndTheFramingsOfTheImages() {
        Map<String, String> parameters = parameters();
        parameters.put("framing-" + FIRST + "Mode", "FOCAL_POINT");
        parameters.put("framing-" + FIRST + "FocalX", "25");
        parameters.put("framing-" + SECOND + "Mode", "FOCAL_POINT");

        ArticleForm form = ArticleForm.read(parameters::get, "en", List.of(FIRST));

        assertThat(form.version()).isEqualTo(4);
        assertThat(form.text()).isEqualTo("a\nb");
        assertThat(form.matches(ARTICLE)).isTrue();
        assertThat(form.framings()).containsOnlyKeys(FIRST);
        assertThat(form.framings().get(FIRST).focalX()).isEqualTo(0.25);
        assertThat(form.variant()).isEqualTo(ARTICLE.variants().get("en"));
    }

    @Test
    void unreadableValuesCountAsAnOutdatedVersionAndNoTitleImage() {
        ArticleForm form = ArticleForm.read(Map.of("version", "x", "titleImage", "")::get, "de", List.of());

        assertThat(form.version()).isEqualTo(ArticleForm.NO_VERSION);
        assertThat(form.titleImage()).isNull();
        assertThat(form.title()).isEmpty();
        assertThat(ArticleForm.read(name -> null, "de", List.of()).version()).isEqualTo(ArticleForm.NO_VERSION);
    }

    @ParameterizedTest
    @CsvSource({"title, x", "teaser, x", "text, x", "titleImage, ''", "titleImageAlt, x"})
    void everyChangedFieldIsUnsaved(final String field, final String value) {
        Map<String, String> parameters = parameters();
        parameters.put(field, value);

        assertThat(ArticleForm.read(parameters::get, "en", List.of()).matches(ARTICLE)).isFalse();
    }

    @Test
    void aLanguageWithoutVariantStartsEmpty() {
        ArticleForm form = ArticleForm.of(ARTICLE, "fr");

        assertThat(form.title()).isEmpty();
        assertThat(form.titleImage()).isEqualTo(FIRST);
        assertThat(form.matches(ARTICLE)).isTrue();
        assertThat(form.withVersion(7).version()).isEqualTo(7);
    }

    @Test
    void aRemovedImageLeavesTheForm() {
        ArticleForm form = new ArticleForm(1, "en", "t", "t", "t", FIRST, "SYN alt",
                Map.of(FIRST, ImageFraming.CENTRE));
        Article without = ARTICLE.detachImage(FIRST, NOW);

        assertThat(form.rebased(ARTICLE)).isEqualTo(form.withVersion(4));
        assertThat(form.rebased(without)).isEqualTo(new ArticleForm(4, "en", "t", "t", "t", null, "", Map.of()));
        assertThat(ArticleForm.of(without, "en").rebased(without).titleImage()).isNull();
    }

    @Test
    void aMarkdownLinkEscapesItsParts() {
        assertThat(MarkdownLinks.link(" SYN [a]\\b \n c ", " https://codex.example.org/a(b) "))
                .isEqualTo("[SYN \\[a\\]\\\\b c](https://codex.example.org/a%28b%29)");
        assertThat(MarkdownLinks.link(null, "https://x")).isEqualTo("[https://x](https://x)");
        assertThat(MarkdownLinks.link(" ", "https://x")).isEqualTo("[https://x](https://x)");
    }
}
