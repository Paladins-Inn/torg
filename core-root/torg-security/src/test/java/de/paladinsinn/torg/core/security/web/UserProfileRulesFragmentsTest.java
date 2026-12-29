/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryOption;
import de.paladinsinn.torg.core.persistence.history.web.HistoryPaging;
import de.paladinsinn.torg.core.persistence.history.web.HistoryRow;
import de.paladinsinn.torg.core.persistence.history.web.HistoryTexts;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Csrf;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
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
import java.util.Locale;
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

    private static String history(final HistoryForm form, final HistoryRow row) {
        return HistoryFragment.render(HistoryView.builder().id("torg-up-history").t(HistoryTexts.forLocale(Locale.ENGLISH))
                .url("/up/1/history").form(form).rows(List.of(row)).paging(HistoryPaging.of(1, 1, page -> "")).build());
    }

    @Test
    void theOwnerResignsTheResignableRoles() {
        var roles = new RoleForm("/up/1/roles", List.of(new RoleChoice("handler", "Handler", true)), List.of(), null,
                List.of(new RoleChoice("judge", "Judge <j>", true)), "/up/1/roles/resign");
        var view = new DetailView("id-1", "Jane", List.of(), List.of("Handler"),
                List.of(new Tab("details", "Details", null, true)), null, roles, null, null, null, null, List.of(),
                null, CSRF);

        var html = render("torg/user-profile/standalone.jte", Map.of("page",
                new UserProfilePage("Jane", UserProfilePage.Kind.DETAIL, view, EN)));

        assertThat(html).contains("action=\"/up/1/roles/resign\"", "name=\"role\" value=\"judge\"",
                "Resign Judge &lt;j&gt;", "You can give up these roles yourself.", "value=\"handler\"");
    }

    @Test
    void theHistoryLabelsTheVisibilityAndOffersTheFormOfAManualEntry() {
        var form = HistoryForm.builder().typeName("visibility").types(List.of(new HistoryOption("public", "Public", true),
                new HistoryOption("secret", "Secret", false))).maxLength(5000).csrfName("_csrf").csrfToken("token-1")
                .errors(List.of(new HistoryForm.Error(HistoryForm.TEXT_INPUT, "Text is required."))).build();

        var html = history(form, HistoryRow.builder().date("2026-12-26 11:00").type("Note").badge("Secret")
                .author("by another user").parts(HistoryRow.Part.plain("A <note>")).build());

        assertThat(html).contains("Secret</span>", "A &lt;note&gt;", "Text is required.", "hx-post=\"/up/1/history\"",
                "name=\"visibility\"", "value=\"public\" selected", "value=\"secret\"", "maxlength=\"5000\"",
                "name=\"_csrf\" value=\"token-1\"", "Add history entry");
    }

    @Test
    void aFormWithoutCsrfAndARowWithoutLabelRenderPlainly() {
        var form = HistoryForm.builder().typeName("visibility").types(List.of(new HistoryOption("private", "Private",
                false))).maxLength(5000).build();
        var html = history(form, HistoryRow.builder().date("t").type("Note").parts(List.of()).build());
        assertThat(html).contains("name=\"visibility\"").doesNotContain("name=\"_csrf\"", "badge text-bg-secondary",
                "torg-up-history-errors");
    }
}
