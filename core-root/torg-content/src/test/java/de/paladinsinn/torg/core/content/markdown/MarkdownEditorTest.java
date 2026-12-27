/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.markdown;

import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The shared Markdown editor (ADR-026): the fragment with its label, hint, error, and texts, the view, and the bundles.
 * The UI tests of the applications prove the script in the browser.
 */
class MarkdownEditorTest {
    private static MarkdownEditorView.MarkdownEditorViewBuilder minimal() {
        return MarkdownEditorView.builder().id("f-text").name("text").label("Text");
    }

    private static String render(final MarkdownEditorView view) {
        TemplateEngine engine = TemplateEngine.create(
                new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-markdown-editor-test-classes"), ContentType.Html,
                MarkdownEditorTest.class.getClassLoader());
        var output = new StringOutput();
        engine.render("torg/markdown/markdownEditor.jte",
                Map.of("view", view, "text", MarkdownEditorTexts.forLocale(Locale.UK)), output);
        return output.toString();
    }

    @Test
    void aPlainEditorIsALabelledTextAreaWithTheTextsOfTheScript() {
        String html = render(minimal().build());

        assertThat(html).contains("<label class=\"form-label\" for=\"f-text\" id=\"f-text-label\">Text</label>",
                "id=\"f-text-keys\" hidden>Press Escape, then Tab or Shift+Tab, to leave the editor.",
                "id=\"f-text\" name=\"text\"", "rows=\"14\"", "data-torg-markdown-editor",
                "data-text-toolbar=\"Formatting tools: {0}\"", "data-text-ordered-list=\"Numbered list\"")
                .doesNotContain("aria-describedby", "aria-invalid", "lang=", "torg-field-note", "is-invalid");
    }

    @Test
    void aFullEditorHasTheNoteTheLanguageTheHintAndTheError() {
        String html = render(minimal().note("(required)").value("<b>*x*</b>").language("de").rows(5).hint("Markdown.")
                .error("Too long.").build());

        assertThat(html).contains("Text <span class=\"torg-field-note\">(required)</span></label>", "rows=\"5\"",
                "lang=\"de\"", "aria-describedby=\"f-text-error f-text-help\"", "aria-invalid=\"true\"",
                "\n&lt;b&gt;*x*&lt;/b&gt;</textarea>", "id=\"f-text-error\">Too long.", "id=\"f-text-help\">Markdown.",
                "torg-markdown-editor-invalid");
    }

    @Test
    void theDescriptionsNameOnlyThePartsThatExist() {
        assertThat(minimal().build().describedBy()).isNull();
        assertThat(minimal().hint("h").build().describedBy()).isEqualTo("f-text-help");
        assertThat(minimal().error("e").build().describedBy()).isEqualTo("f-text-error");
    }

    @ParameterizedTest
    @CsvSource(value = {"NULL,n,l", "'',n,l", "i,NULL,l", "i,'',l", "i,n,NULL", "i,n,''"}, nullValues = "NULL")
    void anEditorNeedsAnIdANameAndALabel(final String id, final String name, final String label) {
        var builder = MarkdownEditorView.builder().id(id).name(name).label(label);

        assertThatThrownBy(builder::build).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theBundlesAreCompleteAndTheTextsFollowTheLanguage() {
        assertThat(ResourceBundleCompleteness.problems(MarkdownEditorTexts.BUNDLE,
                List.of(Locale.GERMAN, Locale.forLanguageTag("es"), Locale.FRENCH), List.of())).isEmpty();
        assertThat(MarkdownEditorTexts.forLocale(Locale.GERMAN).apply("markdown.editor.bold")).isEqualTo("Fett");
        assertThat(MarkdownEditorTexts.forLocale(null).apply("markdown.editor.bold")).isEqualTo("Bold");
        assertThat(MarkdownEditorTexts.forLocale(Locale.JAPANESE).apply("unknown.key")).isEqualTo("unknown.key");
    }

    @Test
    void theEnglishDefaultsOfTheScriptAreTheTextsOfTheBundle() throws IOException {
        String script;
        try (var stream = MarkdownEditorTest.class.getResourceAsStream(
                "/META-INF/resources/torg/js/markdown-editor.js")) {
            script = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        var english = MarkdownEditorTexts.forLocale(Locale.UK);

        for (String key : List.of("toolbar", "heading", "bold", "italic", "unordered-list", "ordered-list", "link")) {
            assertThat(script).contains(": '" + english.apply("markdown.editor." + key) + "'");
        }
    }
}
