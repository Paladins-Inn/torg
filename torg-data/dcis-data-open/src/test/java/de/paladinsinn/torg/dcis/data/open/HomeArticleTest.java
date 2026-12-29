/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.open;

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
 * Check of the open article {@code home.md} and its language variants {@code home.<lang>.md} (ADR-047, ADR-054): the
 * front matter is a valid YAML mapping with a UUID {@code id} and a {@code title}, every variant carries the id of the
 * default file, the slug is the file name, and neither slug nor id clashes with the articles of the
 * application {@code dcis} ({@code changelog}, {@code imprint}) and with the shared legal articles of
 * {@code torg-content} ({@code data-protection}, {@code terms-of-service}), because the application fails at startup
 * on a duplicate. The parser of ADR-054 lives in {@code torg-content}, which this module MUST NOT depend on, so the
 * check reads the front matter itself.
 */
class HomeArticleTest {
    private static final Path ARTICLES = Path.of("src", "main", "resources", "articles");
    private static final Path HOME = ARTICLES.resolve("home.md");
    private static final UUID HOME_ID = UUID.fromString("ac8d0e80-fd42-4211-9770-25bd23580603");

    /** The language variants of the home article with their titles. */
    private static final Map<String, String> VARIANTS = Map.of(
            "home.de.md", "Startseite",
            "home.fr.md", "Accueil",
            "home.es.md", "Inicio");

    /** Slugs and ids of the articles that the application {@code dcis} and {@code torg-content} bring along. */
    private static final Map<String, UUID> OTHER_ARTICLES = Map.of(
            "changelog", UUID.fromString("29b91164-0abb-4551-b007-539e84b80b56"),
            "imprint", UUID.fromString("d3d1c35c-fc50-42ab-92c0-9bd97c496594"),
            "data-protection", UUID.fromString("e2f4b6a0-6c1d-4f0e-9a51-7d3c2b8a1f10"),
            "terms-of-service", UUID.fromString("9c7d3e52-4b8a-4d6f-8e21-5a0b1c4d7e33"));

    @Test
    @DisplayName("the home article has a front matter with a UUID id and a title, followed by a body")
    void theHomeArticleHasAValidFrontMatter() throws IOException {
        String source = source(HOME);

        assertThat(source).startsWith("---\n");
        assertThat(source.indexOf("\n---\n", 3)).as("the front matter is closed").isPositive();
        Map<String, Object> header = header(source);
        assertThat(header).containsOnlyKeys("title", "id");
        assertThat(header.get("title")).isEqualTo("Home");
        assertThat(UUID.fromString(header.get("id").toString())).isEqualTo(HOME_ID);
        assertThat(source.substring(source.indexOf("\n---\n", 3) + 5)).isNotBlank();
    }

    @Test
    @DisplayName("every language variant of the home article carries the id of the default file and a title of its own")
    void theLanguageVariantsShareTheIdOfTheDefaultFile() throws IOException {
        for (Map.Entry<String, String> variant : VARIANTS.entrySet()) {
            String source = source(ARTICLES.resolve(variant.getKey()));
            Map<String, Object> header = header(source);

            assertThat(header).as(variant.getKey()).containsOnlyKeys("title", "id");
            assertThat(header.get("title")).as(variant.getKey()).isEqualTo(variant.getValue());
            assertThat(UUID.fromString(header.get("id").toString())).as(variant.getKey()).isEqualTo(HOME_ID);
            assertThat(source.substring(source.indexOf("\n---\n", 3) + 5)).as(variant.getKey()).isNotBlank();
        }
    }

    @Test
    @DisplayName("the home and the about article with their variants are the only articles of the open data, and slug and id"
            + " are free")
    void theHomeArticleDoesNotClashWithTheOtherArticles() throws IOException {
        try (var files = Files.list(ARTICLES)) {
            assertThat(files.map(path -> path.getFileName().toString()).toList())
                    .containsExactlyInAnyOrder("home.md", "home.de.md", "home.fr.md", "home.es.md",
                            "about.md", "about.de.md", "about.fr.md", "about.es.md");
        }
        UUID id = UUID.fromString(header(source(HOME)).get("id").toString());

        assertThat(OTHER_ARTICLES).doesNotContainKey("home");
        assertThat(OTHER_ARTICLES.values()).doesNotContain(id);
    }

    private static String source(final Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> header(final String source) {
        String yaml = source.substring(4, source.indexOf("\n---\n", 3) + 1);
        return (Map<String, Object>) new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml);
    }
}
