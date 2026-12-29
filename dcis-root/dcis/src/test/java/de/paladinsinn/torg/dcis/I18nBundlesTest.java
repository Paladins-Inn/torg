/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Build time checks of the resource bundles (ADR-044): en and de are complete, fr and es may be partial, every
 * configured slug, clearance level and violation code is translated and every key used by the code exists.
 */
class I18nBundlesTest {
    private static final List<Locale> COMPLETE = List.of(Locale.UK, Locale.GERMAN);
    private static final List<Locale> PARTIAL = List.of(Locale.FRENCH, Locale.forLanguageTag("es-ES"));
    private static final Pattern TEMPLATE_KEY = Pattern.compile("(?:localize|text)\\(\"([^\"]+)\"\\s*[,)]");

    private static Properties load(final String name) throws IOException {
        Properties properties = new Properties();
        try (var reader = new java.io.InputStreamReader(
                new ClassPathResource("i18n/" + name + ".properties").getInputStream(), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }

    @Test
    void messageBundlesAreConsistent() {
        assertThat(ResourceBundleCompleteness.problems("i18n/messages", COMPLETE, PARTIAL)).isEmpty();
    }

    @Test
    void catalogBundlesAreConsistent() {
        assertThat(ResourceBundleCompleteness.problems("i18n/catalog", COMPLETE, PARTIAL)).isEmpty();
    }

    @Test
    void everyConfiguredSlugIsTranslatedInEnglishAndGerman() throws IOException {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yaml"));
        Binder binder = new Binder(ConfigurationPropertySources.from(sources));
        // The cosms live in the table dcis_cosm (ADR-043); these are the ones of the open data and of the test data.
        List<String> cosms = List.of("core-earth", "aysle", "cyberpapacy", "living-land", "nile-empire", "orrorsh",
                "pan-pacifica", "tharkold", "universal", "unknown", "akasha", "mechopotamia", "ukhaan", "the-dead-world",
                "tombspace", "waldeck", "elfame", "fairy-tale-aysle", "aysle-tharkold");
        // The factions live in the table dcis_faction (ADR-043); the configured default faction is the seed faction.
        List<String> factions = List.of(binder.bind("dcis.catalog.default-faction", String.class).get());

        List<String> keys = new ArrayList<>();
        cosms.forEach(slug -> keys.add("cosm." + slug));
        factions.forEach(slug -> keys.add("faction." + slug));
        for (ClearanceLevel level : ClearanceLevel.values()) {
            keys.add("clearance." + level.getFullName());
        }
        keys.add("status.active");
        keys.add("status.retired");

        for (String name : List.of("catalog", "catalog_de")) {
            assertThat(load(name).stringPropertyNames()).as(name).containsAll(keys);
        }
    }

    @Test
    void everyViolationCodeIsTranslatedInEnglishAndGerman() throws IOException {
        List<String> codes = List.of(Violation.REQUIRED, Violation.LENGTH, Violation.PATTERN, Violation.SLUG,
                Violation.PORTRAIT_URL, Violation.UNKNOWN_FACTION, Violation.UNKNOWN_COSM, Violation.RESERVED);

        for (String name : List.of("messages", "messages_de")) {
            assertThat(load(name).stringPropertyNames()).as(name).containsAll(codes);
        }
    }

    @Test
    void everyKeyUsedByTheTemplatesAndTheControllersExists() throws IOException {
        Properties base = load("messages");
        List<String> missing = new ArrayList<>();
        int used = 0;
        for (Path root : List.of(Path.of("src/main/jte"), Path.of("src/main/java"))) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.filter(Files::isRegularFile).toList()) {
                    Matcher matcher = TEMPLATE_KEY.matcher(Files.readString(file));
                    while (matcher.find()) {
                        used++;
                        if (!base.containsKey(matcher.group(1))) {
                            missing.add(file.getFileName() + ": " + matcher.group(1));
                        }
                    }
                }
            }
        }

        assertThat(used).isGreaterThan(50);
        assertThat(missing).isEmpty();
    }

    @Test
    void theTextsOfTheHistoryEntriesAreNoUiTexts() throws IOException {
        // History entries are written in English only (ADR-053); the UI bundles must not offer translations of them.
        for (String name : List.of("messages", "messages_de", "messages_fr", "messages_es")) {
            assertThat(load(name).stringPropertyNames()).as(name)
                    .noneMatch(key -> key.startsWith("history.default.") || key.startsWith("history.owner."));
        }
        Properties english = new Properties();
        try (var reader = new java.io.InputStreamReader(
                new ClassPathResource("dcis/history-texts.properties").getInputStream(), StandardCharsets.UTF_8)) {
            english.load(reader);
        }
        assertThat(english.stringPropertyNames()).contains("history.owner.operative", "history.owner.faction",
                "history.default.created", "history.default.modified", "history.default.deleted",
                "history.default.retired");
        assertThat(new ClassPathResource("dcis/history-texts_de.properties").exists()).isFalse();
    }

    @Test
    void dynamicKeysOfTheApiExist() throws IOException {
        Properties base = load("messages");

        for (String kind : List.of("invalid", "forbidden", "not-found", "bad-request", "invalid-faction",
                "faction-slug-taken", "faction-in-use")) {
            assertThat(base.stringPropertyNames()).contains("api.problem." + kind + ".title",
                    "api.problem." + kind + ".detail");
        }
        assertThat(base.stringPropertyNames()).contains("error.not-found.title", "error.not-found.text",
                "error.forbidden.title", "error.forbidden.text");
    }
}
