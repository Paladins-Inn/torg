/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel;
import gg.jte.ContentType;
import gg.jte.Content;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Both layouts of the Torg Codex include the time zone script of {@code torg-i18n}, which writes the cookie
 * {@code TORG_TZ} (ADR-044).
 */
class TimeZoneScriptLayoutTest {
    private static final String SCRIPT = "<script src=\"/torg/js/time-zone.js\" defer></script>";

    @Test
    void readerLayoutIncludesTheTimeZoneScript() {
        String html = render("codex/layout/page.jte",
                Map.of("nav", NavContextViewModel.create(CatalogArea.PUBLICATION, false)));

        assertThat(html).contains(SCRIPT);
    }

    @Test
    void adminLayoutIncludesTheTimeZoneScript() {
        assertThat(render("admin/layout/page.jte", Map.of())).contains(SCRIPT);
    }

    private static String render(String template, Map<String, Object> params) {
        var all = new java.util.HashMap<>(params);
        all.put("content", (Content) out -> out.writeContent("<p>Body</p>"));
        StringOutput output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render(template, all, output);
        return output.toString();
    }
}
