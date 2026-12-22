/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import com.vladsch.flexmark.util.ast.Node;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property tests with hostile input for the Discord output (ADR-055): backtick runs of every length, fence chains,
 * mentions in text, code, and tables, long tables, and part limits that cut through code blocks. In no part may a
 * fence end early, a fence stay open, or a mention be active. The random input is deterministic (fixed seed).
 */
class DiscordSafetyTest {
    private static final Pattern ESCAPED = Pattern.compile("\\\\.", Pattern.DOTALL);
    private static final List<String> MENTIONS = List.of("@everyone", "@here", "<@", "<#", "</");
    private static final List<String> HOSTILE = List.of("@everyone", "@here", "<@123>", "<@!123>", "<@&456>",
            "<#789>", "</cmd:1>", "`", "``", "```", "````", "`````", "\\", "**", "*", "_", "~~", "[x](https://a.example.org)",
            "> q", "- l", "# h", "|", "\n", " ");

    @Test
    void codeSpansOfEveryBacktickRunStayClosedAndInert() {
        for (var run = 1; run <= 6; run++) {
            var ticks = "`".repeat(run);
            var markdown = "# T\n\n" + ticks + " a`` b```c @everyone <@123> " + ticks;
            render(markdown).forEach(DiscordSafetyTest::assertInert);
            render("# T\n\n\\`" + ticks + "x @here" + ticks + ticks + "y" + ticks)
                    .forEach(DiscordSafetyTest::assertInert);
        }
    }

    @Test
    void fencedBlocksWithFenceChainsKeepTheirFence() {
        var markdown = "# T\n\n~~~~\n```\n````` @here <@&456>\n```\n~~~~\n\nafter";
        var discord = render(markdown);
        assertThat(discord.getFirst()).startsWith("```\n").endsWith("\n```");
        assertThat(discord.getFirst().lines().filter(line -> line.equals("```"))).hasSize(2);
        discord.forEach(DiscordSafetyTest::assertInert);
    }

    @Test
    void tableCellsCannotEndTheirCodeBlockOrMention() {
        var markdown = "# T\n\n| a | b |\n|---|---|\n| ```` x | @everyone `<@123>` |\n| `` ``` `` | <#789> |";
        var discord = render(markdown);
        assertThat(discord).singleElement().satisfies(table -> {
            assertThat(table).startsWith("```\n").endsWith("\n```");
            assertThat(table.lines().filter(line -> line.equals("```"))).hasSize(2);
        });
        assertInert(discord.getFirst());
    }

    @Test
    void randomHostileDocumentsAreSafeInEveryPart() {
        var random = new Random(20261221L);
        for (var round = 0; round < 400; round++) {
            var markdown = "# Title\n\n" + document(random);
            var blocks = render(markdown);
            var limit = DiscordParts.MIN_LIMIT + random.nextInt(150);
            var parts = DiscordParts.split(blocks, limit);
            for (var part : parts) {
                assertThat(part.length()).as("round %d, limit %d", round, limit).isLessThanOrEqualTo(limit);
                assertInert(part);
            }
        }
    }

    private static List<String> render(String markdown) {
        var message = MarkdownMessage.parse(markdown, new LinkPolicy(Set.of()));
        var nodes = new ArrayList<Node>();
        message.document().getChildren().forEach(nodes::add);
        return TextRenderer.DISCORD.blocks(nodes.subList(1, nodes.size()));
    }

    private static String document(Random random) {
        var blocks = new ArrayList<String>();
        var count = 1 + random.nextInt(6);
        for (var i = 0; i < count; i++) {
            blocks.add(switch (random.nextInt(7)) {
                case 0 -> MarkdownEscapingOutput.escape(hostile(random, 30));
                case 1 -> "**" + MarkdownEscapingOutput.escape(hostile(random, 10)) + "** *x* [link](https://a.example.org/p) "
                        + MarkdownEscapingOutput.escape(hostile(random, 20));
                case 2 -> "`".repeat(1 + random.nextInt(4)) + " " + code(random, 20) + " "
                        + "`".repeat(1 + random.nextInt(4));
                case 3 -> "````````\n" + code(random, 60) + "\n" + code(random, 200) + "\n````````";
                case 4 -> "    " + code(random, 80).replace("\n", "\n    ");
                case 5 -> "| a | b |\n|---|---|\n" + ("| " + code(random, 10).replace("|", " ").replace("\n", " ")
                        + " | " + code(random, 10).replace("|", " ").replace("\n", " ") + " |\n").repeat(
                        1 + random.nextInt(20));
                default -> "> - ```\n>   " + code(random, 40).replace("\n", " ") + "\n>   ```";
            });
        }
        return String.join("\n\n", blocks);
    }

    private static String hostile(Random random, int pieces) {
        var text = new StringBuilder();
        for (var i = 0; i < pieces; i++) {
            text.append(HOSTILE.get(random.nextInt(HOSTILE.size())));
        }
        return text.toString();
    }

    /** @return code content with every hostile piece, but no line break inside a line */
    private static String code(Random random, int pieces) {
        return hostile(random, pieces).replace("\n", " ").replace("````````", "``");
    }

    /**
     * A part is inert if its fences are balanced, no line other than a fence holds a backtick run of three, and no
     * mention remains after Discord removes the escaped characters.
     */
    private static void assertInert(String part) {
        var fences = 0;
        for (var line : part.split("\n", -1)) {
            if (DiscordParts.fencePrefix(line) != null) {
                fences++;
            } else {
                assertThat(line).as(part).doesNotContain("```");
            }
        }
        assertThat(fences % 2).as(part).isZero();
        var visible = ESCAPED.matcher(part).replaceAll("");
        for (var mention : MENTIONS) {
            assertThat(visible).as(part).doesNotContain(mention);
        }
    }
}
