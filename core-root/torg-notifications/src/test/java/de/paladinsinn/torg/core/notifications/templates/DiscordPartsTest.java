/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Discord messages are split at block boundaries, then at lines, then at safe positions inside a line. */
class DiscordPartsTest {
    @Test
    void joinsBlocksUpToTheLimit() {
        assertThat(DiscordParts.split(List.of("aaaaaa", "bbbbbb", "cccccc"), 16))
                .containsExactly("aaaaaa\n\nbbbbbb", "cccccc");
        assertThat(DiscordParts.split(List.of(), 16)).isEmpty();
    }

    @Test
    void splitsLongBlocksAtLinesAndLongLinesAtSpaces() {
        assertThat(DiscordParts.split(List.of("aaaa\nbbbb cccc dddd eeee"), 16))
                .containsExactly("aaaa", "bbbb cccc dddd ", "eeee");
    }

    @Test
    void aSplitCodeBlockClosesAndReopensItsFence() {
        var block = "> ```\n> " + "x".repeat(10) + "\n> " + "y".repeat(10) + "\n> ```";
        assertThat(DiscordParts.split(List.of("intro", block), 24)).containsExactly(
                "intro", "> ```\n> xxxxxxxxxx\n> ```", "> ```\n> yyyyyyyyyy\n> ```");
    }

    @Test
    void longCodeLinesAreCutInsideTheFenceButNotInsideASurrogatePair() {
        var parts = DiscordParts.split(List.of("```\n" + "z".repeat(7) + "\uD83D\uDE00" + "z".repeat(20) + "\n```"), 16);
        assertThat(parts).containsExactly("```\nzzzzzzz\n```", "```\n\uD83D\uDE00zzzzzz\n```", "```\nzzzzzzzz\n```",
                "```\nzzzzzz\n```");
    }

    @Test
    void cutsPreferSpacesOutsideInlineMarkupThenSafePositionsThenTokenBoundaries() {
        assertThat(DiscordParts.safeCut("ab **c d** e", 9)).isEqualTo(3);
        assertThat(DiscordParts.safeCut("*abcdefgh* ijkl", 12)).isEqualTo(11);
        assertThat(DiscordParts.safeCut("abcdef[x](<y>)", 8)).isEqualTo(6);
        assertThat(DiscordParts.safeCut("`` a b c d e f ``", 8)).isEqualTo(8);
        assertThat(DiscordParts.safeCut("\\*\\*\\*\\*", 5)).isEqualTo(4);
        assertThat(DiscordParts.safeCut("x😀😀", 4)).isEqualTo(3);
    }

    @Test
    void recognisesFenceLines() {
        assertThat(DiscordParts.fencePrefix("```")).isEmpty();
        assertThat(DiscordParts.fencePrefix("> - 1. ```")).isEqualTo("> - 1. ");
        assertThat(DiscordParts.fencePrefix("text ```")).isNull();
        assertThat(DiscordParts.fencePrefix("``")).isNull();
    }

    @Test
    void theLimitMustLeaveRoomForFences() {
        var block = "x".repeat(DiscordParts.LIMIT + 1);
        assertThat(DiscordParts.split(List.of(block), DiscordParts.LIMIT)).extracting(String::length)
                .containsExactly(2000, 1);
        assertThatThrownBy(() -> DiscordParts.split(List.of("x"), 15)).isInstanceOf(IllegalArgumentException.class);
    }
}
