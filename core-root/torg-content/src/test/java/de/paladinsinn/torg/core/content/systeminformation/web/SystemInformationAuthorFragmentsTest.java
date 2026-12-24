/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/** The history list and the detail view of the system information show the author (ADR-059). */
class SystemInformationAuthorFragmentsTest {
    private static final Function<String, String> TEXT = SystemInformationTexts.forLocale(Locale.ENGLISH);
    private static final Function<String, String> GERMAN = SystemInformationTexts.forLocale(Locale.GERMAN);
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-system-information-author-test-classes"), ContentType.Html,
                SystemInformationAuthorFragmentsTest.class.getClassLoader());
    }

    private static String render(final String template, final Map<String, Object> parameters) {
        var output = new StringOutput();
        engine.render(template, parameters, output);
        return output.toString();
    }

    private static SystemInformationDetailView detail(final String author) {
        return new SystemInformationDetailView(UUID.randomUUID(), false, false, List.of(), null, null, "c", "m",
                "a", "/e", null, "/b", null, null, author);
    }

    @Test
    void theHistoryShowsTheAuthorOfEachRow() {
        var rows = List.of(
                new SystemInformationRow(UUID.randomUUID(), "One", null, null, "x", false, "/1", "/1/e", "Anna Admin"),
                new SystemInformationRow(UUID.randomUUID(), "Two", null, null, "x", false, "/2", "/2/e", null));

        var html = render("torg/system-information/history.jte", Map.of("rows", rows, "text", TEXT));

        assertThat(html).contains(">Author</th>", "<td>Anna Admin</td>", "<td>Not recorded</td>");
    }

    @Test
    void theDetailShowsTheAuthorOrThatItIsNotRecorded() {
        assertThat(render("torg/system-information/detail.jte", Map.of("view", detail("Bert Boss"), "text", TEXT)))
                .contains("Author", "Bert Boss");
        assertThat(render("torg/system-information/detail.jte", Map.of("view", detail(null), "text", GERMAN)))
                .contains("Autor", "Nicht erfasst");
    }

    @Test
    void theRowAndTheViewWithoutAuthorHaveNoAuthor() {
        var row = new SystemInformationRow(UUID.randomUUID(), "One", null, null, null, true, "/1", "/1/e");
        var view = new SystemInformationDetailView(UUID.randomUUID(), true, true, List.of(), null, null, "c", "m",
                null, "/e", null, "/b", null, null);

        assertThat(row.author()).isNull();
        assertThat(view.author()).isNull();
    }
}
