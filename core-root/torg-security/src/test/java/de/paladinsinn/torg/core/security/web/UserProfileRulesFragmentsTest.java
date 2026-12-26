/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Csrf;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.HistoryForm;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.HistoryRow;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.HistoryView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Option;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Paging;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.RoleChoice;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.RoleForm;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Tab;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the parts of the shared JTE fragments that the extensions of the role policy add (ADR-053, ADR-056): the
 * resignation of the owner, the visibility of the history entries, and the form of a manual entry.
 */
class UserProfileRulesFragmentsTest {
    private static final Csrf CSRF = new Csrf("_csrf", "token-1");
    private static final Paging ONE_PAGE = new Paging(1, 1, 1, null, null);
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-rules-test-classes"), ContentType.Html,
                UserProfileRulesFragmentsTest.class.getClassLoader());
    }

    private static String render(final String template, final Map<String, Object> parameters) {
        var output = new StringOutput();
        engine.render(template, parameters, output);
        return output.toString();
    }

    @Test
    void theOwnerResignsTheResignableRoles() {
        var roles = new RoleForm("/up/1/roles", List.of(new RoleChoice("handler", "Handler", true)), List.of(), null,
                List.of(new RoleChoice("judge", "Judge <j>", true)), "/up/1/roles/resign");
        var view = new DetailView("id-1", "Jane", 2L, List.of(), List.of("Handler"),
                List.of(new Tab("details", "Details", null, true)), null, roles, null, null, null, null, List.of(),
                null, CSRF);

        var html = render("torg/user-profile/standalone.jte", Map.of("page",
                new UserProfilePage("Jane", UserProfilePage.Kind.DETAIL, view, EN)));

        assertThat(html).contains("action=\"/up/1/roles/resign\"", "name=\"role\" value=\"judge\"",
                "Resign Judge &lt;j&gt;", "You can give up these roles yourself.", "value=\"handler\"");
    }

    @Test
    void theHistoryLabelsTheVisibilityAndOffersTheFormOfAManualEntry() {
        var form = new HistoryForm("/up/1/history", List.of(new Option("public", "Public", true),
                new Option("secret", "Secret", false)), 5000, CSRF);
        var view = new HistoryView(List.of(new HistoryRow("2026-12-26 11:00", "Note", "A <note>", true, "Secret")),
                ONE_PAGE, form, List.of("Text is required."));

        var html = render("torg/user-profile/history.jte", Map.of("view", view, "t", EN));

        assertThat(html).contains("Secret</span>", "A &lt;note&gt;", "Text is required.", "hx-post=\"/up/1/history\"",
                "name=\"visibility\"", "value=\"public\" selected", "value=\"secret\"", "maxlength=\"5000\"",
                "name=\"_csrf\" value=\"token-1\"", "Add history entry");
    }

    @Test
    void aFormWithoutCsrfAndARowWithoutLabelRenderPlainly() {
        var form = new HistoryForm("/up/1/history", List.of(new Option("private", "Private", false)), 5000, null);
        var html = render("torg/user-profile/history.jte", Map.of("view",
                new HistoryView(List.of(new HistoryRow("t", "Note", null, false)), ONE_PAGE, form, List.of()),
                "t", EN));
        assertThat(html).contains("name=\"visibility\"").doesNotContain("name=\"_csrf\"", "badge text-bg-secondary",
                "torg-up-errors");
    }
}
