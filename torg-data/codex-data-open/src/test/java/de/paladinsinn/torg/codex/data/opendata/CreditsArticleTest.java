/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.opendata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Check of the open article {@code credits.md} (ADR-045, ADR-047): the front matter is a valid YAML mapping with a
 * UUID {@code id} and a {@code title}, the slug is the file name, and neither slug nor id clashes with the articles
 * {@code changelog} and {@code imprint} of the application, because the application fails at startup on a duplicate.
 * The parser of ADR-045 lives in {@code torg-codex}, which this module MUST NOT depend on, so the check reads the front
 * matter itself.
 */
class CreditsArticleTest {
    private static final Path ARTICLES = Path.of("src", "main", "resources", "articles");
    private static final Path CREDITS = ARTICLES.resolve("credits.md");

    /** Slugs and ids of the articles that stay in the application {@code torg-codex} (ADR-047). */
    private static final Map<String, UUID> APPLICATION_ARTICLES = Map.of(
            "changelog", UUID.fromString("b3a08d46-d21c-48f4-a733-db747f9051f3"),
            "imprint", UUID.fromString("d3708f19-f6b8-4c87-a813-7a3872a28f96"));

    @Test
    @DisplayName("the credits have a front matter with a UUID id and a title, followed by a body")
    void theCreditsHaveAValidFrontMatter() throws IOException {
        String source = source();

        assertThat(source).startsWith("---\n");
        assertThat(source.indexOf("\n---\n", 3)).as("the front matter is closed").isPositive();
        Map<String, Object> header = header(source);
        assertThat(header).containsOnlyKeys("title", "id");
        assertThat(header.get("title").toString()).isNotBlank();
        assertThat(UUID.fromString(header.get("id").toString())).isNotNull();
        assertThat(source.substring(source.indexOf("\n---\n", 3) + 5)).isNotBlank();
    }

    @Test
    @DisplayName("the credits and the about article are the only articles of the open data, and the slug and id of the credits are free")
    void theCreditsDoNotClashWithTheArticlesOfTheApplication() throws IOException {
        try (var files = Files.list(ARTICLES)) {
            assertThat(files.map(path -> path.getFileName().toString()).toList())
                    .containsExactlyInAnyOrder("credits.md", "credits.de.md", "about.md", "about.de.md", "about.fr.md", "about.es.md");
        }
        UUID id = UUID.fromString(header(source()).get("id").toString());

        assertThat(APPLICATION_ARTICLES).doesNotContainKey("credits");
        assertThat(APPLICATION_ARTICLES.values()).doesNotContain(id);
    }

    private static String source() throws IOException {
        return Files.readString(CREDITS, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> header(final String source) {
        String yaml = source.substring(4, source.indexOf("\n---\n", 3) + 1);
        return (Map<String, Object>) new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml);
    }
}
