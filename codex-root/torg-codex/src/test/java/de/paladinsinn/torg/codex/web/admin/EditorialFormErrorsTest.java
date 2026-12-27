/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The errors and the required fields of the editorial form (A11Y-16): a failed submission puts "Error: " into the title
 * and gives the summary a focus target, an invalid control carries {@code aria-invalid}, and a required field shows
 * "(required)" and carries {@code required}; the preview is no live region (A11Y-20).
 */
class EditorialFormErrorsTest {
    private static final EditorialViews.Chrome CHROME = new EditorialViews.Chrome("Spells · Torg Codex Administration",
            null, ToastRegionViewModel.empty(), "Quinn", List.of());

    @Test
    void aFailedSubmissionStartsTheTitleWithError() {
        EditorialViews.EditPage page = page(List.of(new EditorialViews.Message("danger", "Not saved.", List.of())),
                List.of());

        assertThat(page.failed()).isTrue();
        assertThat(page.title()).isEqualTo("Error: Spells · Torg Codex Administration");
    }

    @Test
    void aSavedPageKeepsItsTitle() {
        EditorialViews.EditPage page = page(List.of(new EditorialViews.Message("success", "Saved.", List.of())),
                List.of());

        assertThat(page.failed()).isFalse();
        assertThat(page.title()).isEqualTo("Spells · Torg Codex Administration");
    }

    @Test
    void theFormMarksRequiredAndInvalidFieldsAndTheSummaryTakesTheFocus() {
        List<EditorialViews.Input> inputs = List.of(
                EditorialViews.Input.builder().kind("text").name("values.name").id("field-name").label("Name")
                        .required(true).problems(List.of("This field is required.")).build(),
                EditorialViews.Input.builder().kind("integer").name("values.axiom").id("field-axiom").label("Axiom")
                        .build(),
                EditorialViews.Input.builder().kind("enum").name("values.kind").id("field-kind").label("Kind")
                        .required(true).choices(List.of("A")).problems(List.of("Wrong.")).build(),
                EditorialViews.Input.builder().kind("select").name("values.publications").id("field-publications")
                        .label("Publications").multiple(true).required(true).problems(List.of("Assign one."))
                        .build(),
                EditorialViews.Input.builder().kind("markdown").name("values.text").id("field-text").label("Text")
                        .required(true).problems(List.of("Malformed.")).build(),
                EditorialViews.Input.builder().kind("boolean").name("values.flag").id("field-flag").label("Flag")
                        .problems(List.of("Wrong.")).build(),
                EditorialViews.Input.builder().kind("list").name("values.list").id("field-list").label("List")
                        .required(true).build());
        String html = render(page(List.of(new EditorialViews.Message("danger", "Not saved.", List.of("name: x"))),
                inputs));

        assertThat(html).contains("<title>Error: Spells · Torg Codex Administration</title>",
                "id=\"editorial-error-summary\"\n                 tabindex=\"-1\"",
                "data-editorial-form novalidate>",
                "Name <span class=\"codex-required\" aria-hidden=\"true\">(required)</span></label>",
                "List <span class=\"codex-required\" aria-hidden=\"true\">(required)</span></legend>",
                "aria-describedby=\"field-name-problem\"\n                                   aria-invalid=\"true\" required>",
                "aria-describedby=\"field-kind-problem\"\n                                    aria-invalid=\"true\" required>",
                "aria-describedby=\"field-publications-problem\"\n        aria-invalid=\"true\" required",
                "aria-invalid=\"true\" required>\n",
                "aria-describedby=\"field-flag-problem\"\n                                   aria-invalid=\"true\">",
                "<div id=\"editorial-preview\" data-reports-failures>")
                .contains("Axiom</label>")
                .doesNotContain("aria-live=\"polite\">\n");
        assertThat(html).containsPattern("id=\"field-axiom\"\\s+name=\"values.axiom\" value=\"\" inputmode=\"numeric\""
                + "\\s+>");
    }

    private static EditorialViews.EditPage page(final List<EditorialViews.Message> messages,
                                                final List<EditorialViews.Input> inputs) {
        return new EditorialViews.EditPage(CHROME, "spells", "Spells", UUID.randomUUID(), "Spell", "1", inputs,
                messages, false, null);
    }

    private static String render(final EditorialViews.EditPage page) {
        StringOutput output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render("admin/pages/catalogEdit.jte", Map.of("page", page),
                output);
        return output.toString();
    }
}
