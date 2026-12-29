/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.changelog;

import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Renders the shared overview of the applied database changes from its template source. */
class ChangelogFragmentTest {
    private static final Instant EXECUTED = Instant.parse("2026-12-29T10:15:30Z");
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-changelog-test-classes"), ContentType.Html,
                ChangelogFragmentTest.class.getClassLoader());
    }

    private static String render(final Optional<List<AppliedChangeset>> changesets, final Locale locale) {
        var output = new StringOutput();
        engine.render("torg/database/changelog.jte", Map.of("changelog",
                ChangelogView.of(changesets, time -> "at " + time), "text", ChangelogTexts.forLocale(locale)), output);
        return output.toString();
    }

    @Test
    void everyChangesetIsARowWithItsVersionAndTag() {
        var html = render(Optional.of(List.of(
                new AppliedChangeset(2, EXECUTED, "syn-<version>", "syn-data-1.1.0", "syn-data-1.1.0-tag"),
                new AppliedChangeset(1, EXECUTED, "2026-01-01-001-expand", null, null))), Locale.ENGLISH);

        assertThat(html).contains("<time datetime=\"2026-12-29T10:15:30Z\">at 2026-12-29T10:15:30Z</time>",
                "syn-&lt;version&gt;", "<td>syn-data-1.1.0</td>", "<td>syn-data-1.1.0-tag</td>", "2026-01-01-001-expand",
                "Applied database changes").doesNotContain("null");
    }

    @Test
    void aMissingTableAndAnEmptyTableShowANote() {
        assertThat(render(Optional.empty(), Locale.ENGLISH)).contains("no table of Liquibase").doesNotContain("<table");
        assertThat(render(Optional.of(List.of()), Locale.ENGLISH)).contains("No database change is recorded.")
                .doesNotContain("<table");
        assertThat(render(Optional.empty(), Locale.GERMAN)).contains("keine Tabelle von Liquibase");
        assertThat(render(Optional.empty(), Locale.ITALIAN)).as("another language").contains("no table of Liquibase");
    }

    @Test
    void theTextsAreComplete() {
        assertThat(ResourceBundleCompleteness.problems(ChangelogTexts.BUNDLE,
                List.of(Locale.GERMAN, Locale.FRENCH, Locale.of("es")), List.of())).isEmpty();
    }
}
