/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBarView;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the shared JTE fragments of the system information from their template source (ADR-054, ADR-059). The
 * applications compile the same sources; this test compiles them at runtime.
 */
class SystemInformationFragmentsTest {
    private static final Function<String, String> TEXT = SystemInformationTexts.forLocale(Locale.ENGLISH);
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-system-information-test-classes"), ContentType.Html,
                SystemInformationFragmentsTest.class.getClassLoader());
    }

    private static String render(final String template, final Map<String, Object> parameters) {
        var output = new StringOutput();
        engine.render(template, parameters, output);
        return output.toString();
    }

    @Test
    void theBarIsAStickyRegionWithTheSanitisedText() {
        var html = render("torg/system-information/bar.jte", Map.of(
                "bar", new SystemInformationBarView("<p><strong>Maintenance</strong></p>", "en"),
                "label", "System information"));

        assertThat(html).contains("role=\"region\"", "aria-label=\"System information\"", "sticky-top",
                "lang=\"en\"", "<p><strong>Maintenance</strong></p>");
    }

    @Test
    void theBarIsHiddenWithoutAMessage() {
        var parameters = new HashMap<String, Object>();
        parameters.put("bar", null);

        assertThat(render("torg/system-information/bar.jte", parameters)).isBlank();
    }

    @Test
    void theFormShowsTheFieldsAndTheErrors() {
        var view = new SystemInformationFormView("/admin/system-information/1",
                List.of(new SystemInformationTextField("en", "English", "Maintenance <b>", "This value is required.", true),
                        new SystemInformationTextField("de", "Deutsch", "", null, false)),
                "2026-12-24", "", 4L, null, "The end must be after the start.", List.of("Global error"), 5000,
                "/admin/system-information", "_csrf", "token-1");

        var html = render("torg/system-information/form.jte", Map.of("form", view, "text", TEXT));

        assertThat(html).contains("action=\"/admin/system-information/1\"", "name=\"_csrf\"", "value=\"token-1\"",
                "name=\"version\" value=\"4\"", "name=\"texts[en]\"", "name=\"texts[de]\"",
                "Maintenance &lt;b&gt;", "is-invalid", "aria-invalid=\"true\"", "This value is required.",
                "name=\"startDate\" value=\"2026-12-24\"", "name=\"endDate\"", "The end must be after the start.",
                "Global error", "maxlength=\"5000\"", "href=\"/admin/system-information\"", "Save");
        assertThat(html).contains("(required)");
    }

    @Test
    void aNewFormHasNoVersionAndNoCsrfField() {
        var view = new SystemInformationFormView("/new", List.of(new SystemInformationTextField("en", "English", "",
                null, true)), "", "", null, "Start error", null, List.of(), 100, "/back", null, null);

        var html = render("torg/system-information/form.jte", Map.of("form", view, "text", TEXT));

        assertThat(html).doesNotContain("name=\"version\"", "name=\"_csrf\"").contains("Start error");
    }

    @Test
    void theHistoryListsTheRowsWithTheirLinksAndThePager() {
        var id = UUID.randomUUID();
        var rows = List.of(
                new SystemInformationRow(id, "Maintenance", "2026-12-24 00:00", "2026-12-26 23:59", "2026-12-27 10:00",
                        false, "/si/" + id, "/si/" + id + "/edit"),
                new SystemInformationRow(UUID.randomUUID(), "Open", null, null, null, true, "/si/2", "/si/2/edit"));
        gg.jte.Content pager = output -> output.writeContent("<nav class=\"pager\"></nav>");

        var html = render("torg/system-information/history.jte", Map.of("rows", rows, "text", TEXT, "pager", pager));

        assertThat(html).contains("href=\"/si/" + id + "\"", "href=\"/si/" + id + "/edit\"", "2026-12-24 00:00",
                "2026-12-27 10:00", "At once", "Until deleted", "Current", "<nav class=\"pager\"></nav>",
                "aria-label=\"Edit: Maintenance\"");
    }

    @Test
    void anEmptyHistorySaysSo() {
        var html = render("torg/system-information/history.jte", Map.of("rows", List.of(), "text", TEXT));

        assertThat(html).contains("There are no old messages.").doesNotContain("<table");
    }

    @Test
    void theDetailShowsTheTextsAndTheDeleteDialogOfTheCurrentMessage() {
        var view = new SystemInformationDetailView(UUID.randomUUID(), true, true,
                List.of(new SystemInformationTextBlock("de", "Deutsch", "<p>Wartung</p>")), null, null,
                "2026-12-23 10:00", "2026-12-23 11:00", null, "/si/1/edit", "/si/delete", "/si", "_csrf", "token-2");

        var html = render("torg/system-information/detail.jte", Map.of("view", view, "text", TEXT));

        assertThat(html).contains("<p>Wartung</p>", "lang=\"de\"", "Deutsch", "Current", "Shown now", "At once",
                "Until deleted", "2026-12-23 10:00", "2026-12-23 11:00", "href=\"/si/1/edit\"",
                "action=\"/si/delete\"", "value=\"token-2\"", "system-information-delete-modal", "href=\"/si\"")
                .doesNotContain("Archived");
    }

    @Test
    void theDetailOfAnOldMessageHasNoDeleteDialog() {
        var view = new SystemInformationDetailView(UUID.randomUUID(), false, false, List.of(), "2026-12-24 00:00",
                "2026-12-26 23:59", "c", "m", "2026-12-27 10:00", "/e", null, "/b", null, null);

        var html = render("torg/system-information/detail.jte", Map.of("view", view, "text", TEXT));

        assertThat(html).contains("Old", "Not shown now", "Archived", "2026-12-27 10:00", "2026-12-24 00:00")
                .doesNotContain("system-information-delete-modal");
    }
}
