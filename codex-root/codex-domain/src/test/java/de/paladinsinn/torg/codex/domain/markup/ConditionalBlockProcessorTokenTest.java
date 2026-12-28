/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * The token pattern of {@link ConditionalBlockProcessor} reads editorial text and MUST match the same constructs as
 * before while it runs in linear time, also for a {@code <} followed by very many white-space characters.
 */
class ConditionalBlockProcessorTokenTest {
    /** The pattern before the change; its last branch backtracks quadratically on {@code <} and white space. */
    private static final Pattern PREVIOUS = Pattern.compile(
            "<IF:(!?)([a-z0-9-]+)>|</IF>|(?i:<\\s*/?\\s*IF\\b)");

    private static final String[] SPELLINGS = {
            "<IF:a>x</IF>", "<if:a>x</if>", "<If:a>x</If>", "< IF", "<\tIF", "<\nIF", "<  if", "</IF", "</if",
            "< /IF", "</ IF", "< / if", "<\n/\nIF", "<IF", "<if>", "<IF >", "<IFx", "<IF_", "<IF-", "<IF:",
            "<IF:!a>", "< IF:a>", "</IF>", "</ IF>", "<I F", "<", "< ", "</", "<//IF", "<IFIF", "a<IF b<IF c"
    };

    private static List<String> matchesOf(final Pattern pattern, final String text) {
        List<String> found = new ArrayList<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            found.add(matcher.group());
        }
        return found;
    }

    @Test
    void matchesTheSameConstructsAsBeforeForEverySpellingInUse() {
        for (String spelling : SPELLINGS) {
            assertThat(ConditionalBlockProcessor.constructs(spelling))
                    .as("constructs of [%s]", spelling.replace("\n", "\\n").replace("\t", "\\t"))
                    .isEqualTo(matchesOf(PREVIOUS, spelling));
        }
    }

    @Test
    void stillFindsTheLooseSpellingsOfTheTag() {
        assertThat(ConditionalBlockProcessor.constructs("< / if and <\tIF and </ IF>"))
                .containsExactly("< / if", "<\tIF", "</ IF");
        assertThat(ConditionalBlockProcessor.constructs("<IFx and <IF>")).containsExactly("<IF");
    }

    @Test
    void aLessThanSignFollowedByManySpacesIsReadInLinearTime() {
        String text = "<" + " ".repeat(100_000);

        assertTimeoutPreemptively(Duration.ofSeconds(5), () ->
                assertThat(ConditionalBlockProcessor.constructs(text)).isEmpty());
        assertTimeoutPreemptively(Duration.ofSeconds(5), () ->
                assertThat(ConditionalBlockProcessor.dependencies(text)).isPresent());
    }
}
