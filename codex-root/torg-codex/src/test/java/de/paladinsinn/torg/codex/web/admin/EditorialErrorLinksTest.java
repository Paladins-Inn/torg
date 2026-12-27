/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The entries of the error summary of the editorial form link to their controls (accessability.adoc, A11Y-16). */
class EditorialErrorLinksTest {
    private static final List<EditorialCatalog.Issue> ISSUES = List.of(
            new EditorialCatalog.Issue("name", "required", "This field is required."),
            new EditorialCatalog.Issue("revision", "stale", "Somebody saved the entry."));

    private static EditorialViews.EditPage page() {
        var chrome = new EditorialViews.Chrome("Spells · Torg Codex Administration", null,
                ToastRegionViewModel.empty(), "Quinn", List.of());
        var message = new EditorialViews.Message("danger", "Not saved.",
                ISSUES.stream().map(EditorialForms::detail).toList());
        return new EditorialViews.EditPage(chrome, "spells", "Spells", UUID.randomUUID(), "Spell", "1",
                List.of(EditorialViews.Input.builder().kind("text").name("values.name").id("field-name").label("Name")
                        .required(true).build()), List.of(message), false, null);
    }

    @Test
    void anEntryLinksToItsControlAndAnEntryWithoutAControlIsPlainText() {
        var marked = EditorialForms.mark(page(), ISSUES);

        assertThat(marked.messages().getFirst().links()).containsOnly(
                Map.entry("name: This field is required.", "field-name"));
        var output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render("admin/pages/catalogEdit.jte",
                Map.of("page", marked), output);
        assertThat(output.toString()).contains("<a class=\"alert-link\" href=\"#field-name\" data-error-field=\"field-name\">"
                + "name: This field is required.</a>", "<li>revision: Somebody saved the entry.</li>",
                "aria-describedby=\"field-name-problem\"");
    }

    @Test
    void aMessageWithoutProblemsHasNoLinks() {
        assertThat(EditorialForms.mark(page(), List.of()).messages().getFirst().links()).isEmpty();
    }
}
