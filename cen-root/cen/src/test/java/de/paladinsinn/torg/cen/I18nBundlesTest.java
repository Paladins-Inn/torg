/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The UI bundles of CEN are complete in every language (ADR-044), every key of the templates exists, and the draft
 * bundle has the three templates of every kind (ADR-065).
 */
class I18nBundlesTest {
    private static final List<Locale> COMPLETE = List.of(Locale.UK, Locale.GERMAN, Locale.FRENCH,
            Locale.forLanguageTag("es-ES"));
    private static final Pattern TEMPLATE_KEY = Pattern.compile("t\\.text\\(\"([^\"]+)\"\\s*[,)]");

    private static Properties load(final String name) throws IOException {
        Properties properties = new Properties();
        try (var reader = new InputStreamReader(
                I18nBundlesTest.class.getClassLoader().getResourceAsStream("i18n/" + name + ".properties"),
                StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }

    @Test
    void theMessageBundlesAreComplete() {
        assertThat(ResourceBundleCompleteness.problems("i18n/messages", COMPLETE, List.of())).isEmpty();
    }

    @Test
    void everyKeyOfTheTemplatesAndEveryKindExists() throws IOException {
        Properties messages = load("messages");
        try (Stream<Path> templates = Files.walk(Path.of("src", "main", "jte"))) {
            for (Path template : templates.filter(Files::isRegularFile).toList()) {
                Matcher matcher = TEMPLATE_KEY.matcher(Files.readString(template));
                while (matcher.find()) {
                    assertThat(messages).as(template.toString()).containsKey(matcher.group(1));
                }
            }
        }
        for (SourceKind kind : SourceKind.values()) {
            assertThat(messages).containsKeys("kind." + kind.area(), "section." + kind.area());
        }
    }

    @Test
    void theDraftBundleHasTheTemplatesOfEveryKind() throws IOException {
        Properties drafts = load("cen-drafts");
        for (SourceKind kind : SourceKind.values()) {
            assertThat(drafts).containsKeys("draft." + kind.area() + ".title", "draft." + kind.area() + ".teaser",
                    "draft." + kind.area() + ".text");
        }
    }

    @Test
    void everyNoticeHasAText() throws IOException {
        Properties messages = load("messages");
        for (SourceNotice notice : SourceNotice.values()) {
            assertThat(messages).containsKey("editor.notice." + notice.name());
        }
    }
}
