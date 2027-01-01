/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import gg.jte.Content;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the shared article fragment {@code torg/articles/article.jte} from its template source (ADR-054) and checks
 * the language of the shown variant (A11Y-14, WCAG 3.1.2): title and content carry it as {@code lang}, the note in the
 * language of the UI does not.
 */
class ArticleFragmentLanguageTest {
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-article-test-classes"), ContentType.Html,
                ArticleFragmentLanguageTest.class.getClassLoader());
    }

    private static String render(final Map<String, Object> extra) {
        var parameters = new HashMap<String, Object>(Map.of(
                "title", "Changelog",
                "homeLabel", "Startseite",
                "homeHref", "/",
                "content", (Content) output -> output.writeContent("<p>Fixed a bug.</p>")));
        parameters.putAll(extra);
        var output = new StringOutput();
        engine.render("torg/articles/article.jte", parameters, output);
        return output.toString();
    }

    @Test
    void theTitleAndTheContentCarryTheLanguageOfTheShownVariant() {
        var html = render(Map.of("contentLanguage", "en",
                "notice", "Dieser Artikel ist nicht auf Deutsch verfügbar.",
                "languages", ArticleLanguage.of(List.of(Locale.ENGLISH, Locale.GERMAN), Locale.ENGLISH)));

        assertThat(html).contains(
                "<div class=\"torg-article-title\" lang=\"en\"><h1 class=\"h2 mb-0\">Changelog</h1></div>",
                "<div class=\"torg-article-content\" lang=\"en\">", "<p>Fixed a bug.</p>",
                "<span>Dieser Artikel ist nicht auf Deutsch verfügbar.</span>");
        assertThat(html.indexOf("torg-article-notice")).isLessThan(html.indexOf("torg-article-content"));
    }

    @Test
    void anAddonStandsBesideTheTitleAndOutsideTheHeading() {
        var html = render(Map.of("titleAddon", (Content) output -> output.writeContent("<span>AI</span>")));

        assertThat(html).contains("<div class=\"torg-article-title d-flex align-items-center gap-3\">"
                + "<h1 class=\"h2 mb-0\">Changelog</h1><span>AI</span></div>");
    }

    @Test
    void withoutALanguageTheFragmentSetsNoLang() {
        var html = render(Map.of());

        assertThat(html).contains("<div class=\"torg-article-title\"><h1 class=\"h2 mb-0\">Changelog</h1></div>",
                "<div class=\"torg-article-content\">",
                "<p>Fixed a bug.</p>").doesNotContain("lang=");
    }
}
