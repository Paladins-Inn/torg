/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import com.vladsch.flexmark.util.ast.Node;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain text and Discord Markdown from the same syntax tree, with fixed expected outputs. */
class TextRendererTest {
    static final String RICH = String.join("\n",
            "# Title *one*",
            "",
            "Para with *em*, **strong**, `code`, `` a`b ``, ` xy`, `   `, `a`, a\\*b &amp; <span>x</span>",
            "soft line\\",
            "hard line",
            "",
            "## Second",
            "",
            "#### Fourth",
            "",
            "> quote **q**",
            ">",
            "> second",
            "",
            "- one",
            "- two",
            "  - nested",
            "",
            "3. three",
            "4. four",
            "",
            "---",
            "",
            "```",
            "fenced ``` inside",
            "```",
            "",
            "    indented",
            "",
            "```",
            "```",
            "",
            "| A | Bee |",
            "|---|:---:|",
            "| 1 | 2 |",
            "",
            "[ok](https://dcis.example.org/a(b)) [bad](https://evil.example.net/) [js](javascript:alert(1)) "
                    + "[mail](mailto:a@example.org) [https://dcis.example.org/](https://dcis.example.org/)",
            "<https://dcis.example.org/auto> <https://evil.example.net/auto> <a@example.org>",
            "![alt](https://dcis.example.org/i.png) [![img](https://evil.example.net/x.png)](https://evil.example.net/)",
            "[ref] and [text][ref]",
            "",
            "[ref]: https://dcis.example.org/ref",
            "",
            "<div onclick=\"x\">block</div>");

    static List<Node> blocks(MarkdownMessage message) {
        var nodes = new ArrayList<Node>();
        message.document().getChildren().forEach(nodes::add);
        return nodes;
    }

    private static MarkdownMessage rich() {
        return MarkdownMessage.parse(RICH, new LinkPolicy(Set.of("dcis.example.org")));
    }

    @Test
    void rendersPlainTextWithoutMarkup() {
        assertThat(String.join("\n\n", TextRenderer.PLAIN.blocks(blocks(rich())))).isEqualTo(String.join("\n",
                "Title one",
                "=========",
                "",
                "Para with em, strong, code, a`b,  xy,    , a, a*b & <span>x</span>",
                "soft line",
                "hard line",
                "",
                "Second",
                "------",
                "",
                "Fourth",
                "------",
                "",
                "> quote q",
                "> ",
                "> second",
                "",
                "- one",
                "- two",
                "  - nested",
                "",
                "3. three",
                "4. four",
                "",
                "----------",
                "",
                "    fenced ``` inside",
                "",
                "    indented",
                "",
                "A | Bee",
                "1 | 2",
                "",
                "ok (https://dcis.example.org/a(b)) bad js mail https://dcis.example.org/",
                "https://dcis.example.org/auto https://evil.example.net/auto a@example.org",
                "alt img",
                "ref and text",
                "",
                "<div onclick=\"x\">block</div>"));
    }

    @Test
    void rendersDiscordMarkdownWithEscapedText() {
        assertThat(String.join("\n\n", TextRenderer.DISCORD.blocks(blocks(rich())))).isEqualTo(String.join("\n",
                "# Title *one*",
                "",
                "Para with *em*\\, **strong**\\, `` code ``\\, `` a`\u200Bb ``\\, ``  xy ``\\, ``     ``\\, `` a ``\\, a\\*b \\& \\<span\\>x"
                        + "\\<\\/span\\> soft line",
                "hard line",
                "",
                "## Second",
                "",
                "**Fourth**",
                "",
                "> quote **q**",
                "> ",
                "> second",
                "",
                "- one",
                "- two",
                "  - nested",
                "",
                "3. three",
                "4. four",
                "",
                "───",
                "",
                "```",
                "fenced `\u200B`\u200B`\u200B inside",
                "```",
                "",
                "```",
                "indented",
                "```",
                "",
                "```",
                "",
                "```",
                "",
                "```",
                "A | Bee",
                "1 | 2",
                "```",
                "",
                "[ok](<https://dcis.example.org/a%28b%29>) bad js mail "
                        + "[https\\:\\/\\/dcis\\.example\\.org\\/](<https://dcis.example.org/>) "
                        + "<https://dcis.example.org/auto> https\\:\\/\\/evil\\.example\\.net\\/auto a\\@example\\.org "
                        + "alt img ref and text",
                "",
                "\\<div onclick\\=\\\"x\\\"\\>block\\<\\/div\\>"));
    }

    @Test
    void inlineRendersTheTextOfANode() {
        assertThat(TextRenderer.PLAIN.inline(rich().title())).isEqualTo("Title one");
        assertThat(TextRenderer.DISCORD.inline(rich().title())).isEqualTo("Title *one*");
    }
}
