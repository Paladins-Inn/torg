/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The values of the sitemap accept only relative paths, so no entry can name another host (ADR-069). */
class SitemapEntryTest {

    @Test
    void anEntryKeepsItsPathTimeAndACopyOfItsAlternates() {
        Instant time = Instant.parse("2026-12-31T10:15:30Z");
        List<SitemapAlternate> alternates = new ArrayList<>(List.of(new SitemapAlternate("de", "/a?lang=de")));

        SitemapEntry entry = new SitemapEntry("/a?lang=en", time, alternates);
        alternates.clear();

        assertThat(entry.path()).isEqualTo("/a?lang=en");
        assertThat(entry.lastModified()).isEqualTo(time);
        assertThat(entry.alternates()).containsExactly(new SitemapAlternate("de", "/a?lang=de"));
        assertThat(new SitemapEntry("/b", null, null).alternates()).isEmpty();
        assertThat(SitemapEntry.of("/c")).isEqualTo(new SitemapEntry("/c", null, List.of()));
        assertThat(SitemapEntry.of("/d", time)).isEqualTo(new SitemapEntry("/d", time, List.of()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "relative", "//evil.example/x", "/\\evil.example", "https://evil.example/",
        "/a b", "/a\tb", "/a\nb", "/a\u007fb"})
    void aPathMustBeRelativeWithoutWhiteSpace(final String path) {
        assertThatThrownBy(() -> SitemapEntry.of(path)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aPathIsRequired() {
        assertThatThrownBy(() -> SitemapEntry.of(null)).isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "de", "fra", "pt-BR", "zh-Hant-TW", "x-default"})
    void anAlternateTakesALanguageTag(final String language) {
        assertThat(new SitemapAlternate(language, "/a").language()).isEqualTo(language);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "EN", "e", "x-other", "de_DE", "en\"x"})
    void anAlternateRefusesAnythingElse(final String language) {
        assertThatThrownBy(() -> new SitemapAlternate(language, "/a")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anAlternateNeedsALanguageAndARelativePath() {
        assertThatThrownBy(() -> new SitemapAlternate(null, "/a")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SitemapAlternate("en", "//evil.example"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void robotsRulesCopyTheirListsAndCheckThem() {
        RobotsRules rules = new RobotsRules(List.of("slowly"), Duration.ofSeconds(10), List.of("/api/"));

        assertThat(rules.comments()).containsExactly("slowly");
        assertThat(rules.crawlDelay()).isEqualTo(Duration.ofSeconds(10));
        assertThat(rules.disallowed()).containsExactly("/api/");
        assertThat(new RobotsRules(null, null, null)).isEqualTo(RobotsRules.allowAll());
        assertThatThrownBy(() -> new RobotsRules(List.of("a\nUser-agent: evil"), null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RobotsRules(List.of("a\rb"), null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RobotsRules(List.of(), Duration.ZERO, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RobotsRules(List.of(), Duration.ofSeconds(-1), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RobotsRules(List.of(), null, List.of("api")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
