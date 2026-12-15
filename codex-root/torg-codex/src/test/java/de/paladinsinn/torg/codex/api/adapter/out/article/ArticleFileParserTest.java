/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.adapter.out.article;

import de.paladinsinn.torg.codex.domain.model.Article;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The YAML front matter of the article files (ADR-045) yields id and title and is removed from the text.
 */
class ArticleFileParserTest {
    private static final String ID = "b3a08d46-d21c-48f4-a733-db747f9051f3";

    @Test
    void readsIdAndTitleAndStripsTheFrontMatterFromTheText() {
        Article article = ArticleFileParser.parse("changelog",
                "---\ntitle: \"Changelog\"\nid: " + ID + "\n---\n## Version 1.3.1\n* Fixed.\n");

        assertThat(article.id()).isEqualTo(UUID.fromString(ID));
        assertThat(article.slug()).isEqualTo("changelog");
        assertThat(article.title()).isEqualTo("Changelog");
        assertThat(article.text()).isEqualTo("## Version 1.3.1\n* Fixed.\n");
    }

    @Test
    void acceptsUnquotedValuesWindowsLineEndingsAndASeparatingBlankLine() {
        Article article = ArticleFileParser.parse("credits",
                "---\r\nid: \"" + ID + "\"\r\ntitle:   Credits  \r\n---\r\n\r\n* Icons\r\n");

        assertThat(article.title()).isEqualTo("Credits");
        assertThat(article.text()).isEqualTo("* Icons\n");
    }

    @Test
    void anArticleMayHaveNoBody() {
        assertThat(ArticleFileParser.parse("empty", "---\nid: " + ID + "\ntitle: Empty\n---").text()).isEmpty();
        assertThat(ArticleFileParser.parse("empty", "---\nid: " + ID + "\ntitle: Empty\n---\n").text()).isEmpty();
    }

    @Test
    void theFrontMatterIsMandatoryAndMustBeClosed() {
        assertThatThrownBy(() -> ArticleFileParser.parse("plain", "## No header"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("'plain'").hasMessageContaining("front matter");
        assertThatThrownBy(() -> ArticleFileParser.parse("open", "---\nid: " + ID + "\ntitle: Open\n"))
                .hasMessageContaining("unclosed");
        assertThatThrownBy(() -> ArticleFileParser.parse("dashes", "---\nid: " + ID + "\ntitle: X\n----\nbody"))
                .hasMessageContaining("unclosed");
    }

    @ParameterizedTest
    @ValueSource(strings = {"---\n---\nbody", "---\n- id\n- title\n---\nbody"})
    void theFrontMatterMustBeAMapping(final String source) {
        assertThatThrownBy(() -> ArticleFileParser.parse("list", source)).hasMessageContaining("no YAML mapping");
    }

    @Test
    void malformedYamlIsReportedWithTheSlug() {
        assertThatThrownBy(() -> ArticleFileParser.parse("broken", "---\ntitle: \"unterminated\n---\nbody"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("'broken' has an invalid front matter");
    }

    @Test
    void idAndTitleAreRequiredAndTheIdMustBeAUuid() {
        assertThatThrownBy(() -> ArticleFileParser.parse("a", "---\ntitle: A\n---\n")).hasMessageContaining("no 'id'");
        assertThatThrownBy(() -> ArticleFileParser.parse("a", "---\nid: 42\ntitle: A\n---\n"))
                .hasMessageContaining("invalid 'id': 42");
        assertThatThrownBy(() -> ArticleFileParser.parse("a", "---\nid: " + ID + "\n---\n")).hasMessageContaining("no 'title'");
        assertThatThrownBy(() -> ArticleFileParser.parse("a", "---\nid: " + ID + "\ntitle: \" \"\n---\n"))
                .hasMessageContaining("no 'title'");
    }
}
