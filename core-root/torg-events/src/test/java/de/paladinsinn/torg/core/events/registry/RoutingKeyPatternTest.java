/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.registry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoutingKeyPatternTest {

    @ParameterizedTest(name = "{0} ~ {1} = {2}")
    @CsvSource({
            "dcis.mission.created, dcis.mission.created, true",
            "dcis.mission.created, dcis.mission.updated, false",
            "dcis.mission.created, dcis.mission, false",
            "dcis.*.created, dcis.mission.created, true",
            "dcis.*.created, dcis.created, false",
            "dcis.*.created, dcis.a.b.created, false",
            "dcis.*, dcis.mission, true",
            "dcis.*, dcis, false",
            "dcis.#, dcis, true",
            "dcis.#, dcis.mission, true",
            "dcis.#, dcis.mission.created, true",
            "dcis.#, torg-codex.cluster.state, false",
            "#, dcis.mission.created, true",
            "#, dcis, true",
            "#.created, dcis.mission.created, true",
            "#.created, created, true",
            "#.created, dcis.created.not, false",
            "dcis.#.created, dcis.created, true",
            "dcis.#.created, dcis.a.b.created, true",
            "*.#.created, created, false",
            "*.#.created, dcis.created, true",
            "#.#, dcis, true",
            "*, dcis, true",
            "*, dcis.mission, false",
            "a.#, b, false"
    })
    void matchesWithTheSemanticsOfATopicExchange(final String pattern, final String routingKey,
                                                 final boolean expected) {
        assertThat(new RoutingKeyPattern(pattern).matches(routingKey)).isEqualTo(expected);
    }

    @Test
    void hashMatchesAnEmptyRoutingKeyButNotNull() {
        assertThat(new RoutingKeyPattern("#").matches("")).isTrue();
        assertThat(new RoutingKeyPattern("#").matches(null)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "dcis..created", "dcis.", "dcis.mission*", "dcis.Mission", "dcis.mis_sion", "a.#b"})
    void rejectsInvalidPatterns(final String pattern) {
        assertThatThrownBy(() -> new RoutingKeyPattern(pattern))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(pattern);
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> new RoutingKeyPattern(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void anyMatchesChecksAllPatterns() {
        List<RoutingKeyPattern> patterns = List.of(new RoutingKeyPattern("dcis.mission.*"),
                new RoutingKeyPattern("dcis.report.#"));

        assertThat(RoutingKeyPattern.anyMatches(patterns, "dcis.report.created")).isTrue();
        assertThat(RoutingKeyPattern.anyMatches(patterns, "dcis.mission.created")).isTrue();
        assertThat(RoutingKeyPattern.anyMatches(patterns, "dcis.briefing.created")).isFalse();
        assertThat(RoutingKeyPattern.anyMatches(List.of(), "dcis.briefing.created")).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"dcis.mission.created, true", "torg-codex.cluster.library-sync-state, true", "dcis, false",
            "dcis.*.created, false", "dcis.#, false", "Dcis.mission, false", "dcis..mission, false"})
    void validatesRoutingKeysOfEventTypes(final String routingKey, final boolean expected) {
        assertThat(RoutingKeyPattern.isValidRoutingKey(routingKey)).isEqualTo(expected);
    }

    @Test
    void aVeryLongRoutingKeyIsCheckedWithoutADeepStack() {
        String key = "dcis" + ".a".repeat(100_000);

        assertThat(RoutingKeyPattern.isValidRoutingKey(key)).isTrue();
        assertThat(RoutingKeyPattern.isValidRoutingKey(key + ".")).isFalse();
    }

    @Test
    void nullIsNoValidRoutingKey() {
        assertThat(RoutingKeyPattern.isValidRoutingKey(null)).isFalse();
    }

    @Test
    void printsThePattern() {
        assertThat(new RoutingKeyPattern("dcis.#")).hasToString("dcis.#");
    }
}
