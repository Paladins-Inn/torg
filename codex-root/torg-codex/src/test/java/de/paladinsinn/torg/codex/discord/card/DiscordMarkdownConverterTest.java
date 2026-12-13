/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.card;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DiscordMarkdownConverterTest {

    private static final String BASE = "https://codex.example";

    private final DiscordMarkdownConverter converter = new DiscordMarkdownConverter(BASE);

    @Test
    void nullAndBlankInputGiveAnEmptyString() {
        assertThat(converter.convert(null)).isEmpty();
        assertThat(converter.convert("")).isEmpty();
        assertThat(converter.convert("   \n ")).isEmpty();
    }

    @Test
    void paragraphsAreSeparatedByABlankLine() {
        assertThat(converter.convert("<p>First</p><p>Second</p>")).isEqualTo("First\n\nSecond");
    }

    @Test
    void boldAndItalicAreKept() {
        String markdown = converter.convert("<p><strong>bold</strong> and <em>italic</em></p>");

        assertThat(markdown).contains("**bold**").containsPattern("[*_]italic[*_]");
    }

    @Test
    void listsAreConverted() {
        String markdown = converter.convert("<ul><li>one</li><li>two</li></ul>");

        assertThat(markdown).containsPattern("(?m)^[-*] one$").containsPattern("(?m)^[-*] two$");
    }

    @Test
    void headingsUseAtxSyntax() {
        String markdown = converter.convert("<h1>Title</h1><h2>Sub</h2>");

        assertThat(markdown).contains("# Title").contains("## Sub")
                .doesNotContain("=====").doesNotContain("-----");
    }

    @Test
    void gameTokenUsesItsTitle() {
        String markdown = converter.convert(
                "<p>Spend <span class=\"game-token game-token-possibilities\" title=\"Possibilities\"></span> now</p>");

        assertThat(markdown).isEqualTo("Spend \\[Possibilities\\] now");
    }

    @Test
    void gameTokenWithoutTitleUsesTheClassSuffix() {
        String markdown = converter.convert("<p><span class=\"game-token game-token-fate\"></span></p>");

        assertThat(markdown).isEqualTo("\\[fate\\]");
    }

    @Test
    void gameTokenWithBlankTitleUsesTheClassSuffix() {
        String markdown = converter.convert("<p><span class=\"game-token game-token-fate\" title=\"  \"></span></p>");

        assertThat(markdown).isEqualTo("\\[fate\\]");
    }

    @Test
    void gameTokenWithoutSuffixClassIsCalledToken() {
        String markdown = converter.convert("<p><span class=\"game-token\"></span></p>");

        assertThat(markdown).isEqualTo("\\[token\\]");
    }

    @Test
    void siteRelativeLinksBecomeAbsolute() {
        String markdown = converter.convert("<p><a href=\"/spells/fireball\">Fireball</a></p>");

        assertThat(markdown).isEqualTo("[Fireball](" + BASE + "/spells/fireball)");
    }

    @Test
    void absoluteLinksStayUntouched() {
        String markdown = converter.convert("<p><a href=\"https://other.example/x\">Other</a></p>");

        assertThat(markdown).isEqualTo("[Other](https://other.example/x)");
    }

    @Test
    void tableAtTheEndOfTheTextIsFenced() {
        String markdown = converter.convert(
                "<p>Intro</p><table><thead><tr><th>A</th><th>B</th></tr></thead>"
                        + "<tbody><tr><td>1</td><td>2</td></tr></tbody></table>");

        assertThat(markdown).startsWith("Intro").endsWith("```");
        assertThat(markdown.split("```", -1)).hasSize(3);
        assertThat(markdown).contains("```\n|");
    }

    @Test
    void tableFollowedByTextIsClosedBeforeTheText() {
        String markdown = converter.convert(
                "<table><thead><tr><th>A</th></tr></thead><tbody><tr><td>1</td></tr></tbody></table><p>After</p>");

        assertThat(markdown).startsWith("```\n|").endsWith("After");
        assertThat(markdown).containsPattern("(?s)```\\s+After");
        assertThat(markdown.split("```", -1)).hasSize(3);
    }

    @Test
    void absoluteAppendsThePathToTheBaseUrl() {
        assertThat(converter.absolute("/spells")).isEqualTo(BASE + "/spells");
    }

    @Test
    void baseUrlIsStripped() {
        assertThat(new DiscordMarkdownConverter("  " + BASE + " ").absolute("/x")).isEqualTo(BASE + "/x");
    }

    @Test
    void withoutBaseUrlAbsoluteIsNull() {
        assertThat(new DiscordMarkdownConverter(null).absolute("/x")).isNull();
        assertThat(new DiscordMarkdownConverter("   ").absolute("/x")).isNull();
    }

    @Test
    void withoutBaseUrlRelativeLinksStayRootRelative() {
        String markdown = new DiscordMarkdownConverter(null).convert("<p><a href=\"/spells/x\">X</a></p>");

        assertThat(markdown).isEqualTo("[X](/spells/x)");
    }
}
