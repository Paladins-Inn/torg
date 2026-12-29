/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The admin pages use the codex reader theme and lead through a left sidebar like the reader (ADR-020, ADR-029);
 * the detached preview window keeps the plain themed shell without navigation.
 */
class AdminLayoutThemeTest {
    private static final List<EditorialViews.Option> AREAS = List.of(
            new EditorialViews.Option("/admin/catalog/spells", "Spells", true),
            new EditorialViews.Option("/admin/catalog/perks", "Perks", false));

    @Test
    void adminShellUsesTheCodexThemeAndLeadsThroughTheLeftSidebar() {
        String html = render(Map.of("editor", "Quinn <Editor>", "areas", AREAS));

        assertThat(html).contains(
                "<body class=\"codex-reader-theme codex-admin-theme\"",
                "<link rel=\"icon\" href=\"/themes/codex/img/favicon.ico\"",
                "<link rel=\"stylesheet\" href=\"/themes/codex/codex.css\">",
                "<link rel=\"stylesheet\" href=\"/themes/admin/admin.css\">",
                "href=\"#admin-main\"",
                "<main id=\"admin-main\"",
                "id=\"adminSidebar\"",
                "data-bs-target=\"#adminSidebar\"",
                "<nav aria-label=\"Administration navigation\"",
                "alt=\"Torg Codex Administration\"",
                "class=\"nav-link py-1 active\" href=\"/admin/catalog/spells\"",
                "aria-current=\"page\">Spells</a>",
                "class=\"nav-link py-1\" href=\"/admin/catalog/perks\"",
                "id=\"admin-editor\"",
                "Quinn &lt;Editor&gt;",
                "href=\"/\"")
                .doesNotContain("data-bs-theme=\"dark\"", "codex-admin-navbar", "Quinn <Editor>", "/admin/editors");
        assertThat(html.substring(html.indexOf("href=\"/admin/catalog/perks\""), html.indexOf("Perks</a>")))
                .doesNotContain("aria-current");
    }

    /** The logo of the Torg Codex stands in the sidebar and in the bar of the narrow layout (ADR-029). */
    @Test
    void adminShellShowsTheLogoOfTheTorgCodex() {
        String html = render(Map.of("editor", "Quinn", "areas", AREAS));

        assertThat(html.split("<img src=\"/themes/codex/img/codex_logo.png\" alt=\"Torg Codex Administration\"", -1))
                .hasSize(3);
    }

    @Test
    void adminShellWithoutEditorOffersNoDisplayNameLink() {
        String html = render(Map.of());

        assertThat(html).contains("id=\"adminSidebar\"", "id=\"editorial-areas\"")
                .doesNotContain("id=\"admin-editor\"");
    }

    @Test
    void previewWindowKeepsTheThemeButHasNoNavigation() {
        String html = render(Map.of("editor", "Quinn", "navigation", false));

        assertThat(html).contains("codex-reader-theme codex-admin-theme", "<main id=\"admin-main\"")
                .doesNotContain("id=\"adminSidebar\"", "codex-top-bar", "Administration navigation",
                        "id=\"admin-editor\"");
    }

    private static String render(Map<String, Object> params) {
        Map<String, Object> all = new HashMap<>(params);
        all.put("content", (gg.jte.Content) out -> out.writeContent("<p>Body</p>"));
        StringOutput output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render("admin/layout/page.jte", all, output);
        return output.toString();
    }
}
