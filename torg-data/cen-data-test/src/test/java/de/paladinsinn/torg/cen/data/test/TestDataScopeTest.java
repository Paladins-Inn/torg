/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.test;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scope check of the synthetic test data (ADR-047, testing concept): fixed counts, synthetic texts, the synthetic
 * article of the about page, and no real account names or personal data.
 */
class TestDataScopeTest {
    private static final Path DB = Path.of("src", "main", "resources", "db");
    private static final Path ARTICLES = Path.of("src", "main", "resources", "articles");
    private static final Path DATA = DB.resolve("load").resolve("cen-test-news.yaml");
    private static final Set<String> FORBIDDEN = Set.of("klenkes74", "rlichti", "roland", "lichti", "kaiserpfalz",
            "@");

    @Test
    void holdsExactlyTheExpectedDataFile() throws IOException {
        try (var stream = Files.list(DB.resolve("load"))) {
            assertThat(stream.map(path -> path.getFileName().toString()).toList())
                    .containsExactly("cen-test-news.yaml");
        }
    }

    @Test
    void holdsTwoSourcesTwoArticlesAndTwoVariants() throws IOException {
        String data = Files.readString(DATA);

        assertThat(count(data, "tableName: cen_source\\n")).isEqualTo(2);
        assertThat(count(data, "tableName: cen_source_faction\\n")).isEqualTo(2);
        assertThat(count(data, "tableName: cen_article\\n")).isEqualTo(2);
        assertThat(count(data, "tableName: cen_article_variant\\n")).isEqualTo(2);
        assertThat(count(data, "tableName: cen_article_image\\n")).isZero();
    }

    @Test
    void everyTextIsSynthetic() throws IOException {
        Matcher matcher = Pattern.compile("name: (name|summary|long_text|title|teaser|text), value: ([^}]+)}")
                .matcher(Files.readString(DATA));
        int texts = 0;
        while (matcher.find()) {
            assertThat(matcher.group(2)).startsWith("SYN ");
            texts++;
        }

        assertThat(texts).isEqualTo(11);
    }

    @Test
    void containsNoRealAccountNamesOrPersonalData() throws IOException {
        try (var stream = Files.walk(DB)) {
            for (Path file : stream.filter(Files::isRegularFile).toList()) {
                String content = Files.readString(file).toLowerCase(Locale.ROOT);
                assertThat(FORBIDDEN).as(file.toString()).noneMatch(content::contains);
            }
        }
    }

    @Test
    void holdsOnlyTheSyntheticArticleOfTheAboutPage() throws IOException {
        try (var stream = Files.list(ARTICLES)) {
            assertThat(stream.map(path -> path.getFileName().toString()).toList()).containsExactly("about.md");
        }
        String content = Files.readString(ARTICLES.resolve("about.md"));

        assertThat(content).startsWith("---\n").contains("\nid: ").contains("\ntitle: ").contains("Synthetic");
        assertThat(FORBIDDEN).noneMatch(content.toLowerCase(Locale.ROOT)::contains);
    }

    private static int count(final String text, final String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }
}
