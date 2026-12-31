/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.BriefingHandlerBlocksView;
import de.paladinsinn.torg.dcis.web.model.CsrfViewModel;
import de.paladinsinn.torg.dcis.web.model.Frame;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The template of the handler blocks of a briefing (ADR-056): both lists with their forms, the empty lists, and the
 * error summary. All data is synthetic.
 */
class BriefingHandlerBlocksTemplateTest {
    private static final String TEMPLATE = "dcis/pages/briefingHandlerBlocks.jte";

    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);
    private final MessageLocalizer t = TestLocalizer.create();

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    private Frame frame(final boolean csrf) {
        return new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "syn", csrf ? new CsrfViewModel("_csrf", "X-CSRF-TOKEN", "token-1") : null, "/ctx/briefings",
                List.of());
    }

    private String render(final BriefingHandlerBlocksView view) {
        StringOutput output = new StringOutput();
        engine.render(TEMPLATE, Map.<String, Object>of("view", view), output);
        return output.toString();
    }

    @Test
    void theListsOfferBlockAndUnblockWithTheCsrfToken() {
        String html = render(new BriefingHandlerBlocksView(frame(true), "/ctx/briefings/b1",
                List.of(new BriefingHandlerBlocksView.HandlerRow("h1", "SYN Blocked", "SYN Operative")),
                List.of(new BriefingHandlerBlocksView.HandlerRow("h2", "SYN Candidate", "")), List.of()));

        assertThat(html).contains("action=\"/ctx/briefings/b1/blocked-handlers/unblock\"",
                "action=\"/ctx/briefings/b1/blocked-handlers/block\"", "value=\"h1\"", "value=\"h2\"",
                "SYN Blocked", "(SYN Operative)", "SYN Candidate", "value=\"token-1\"",
                t.text("briefing.blocked-handlers.unblock-named", "SYN Blocked"), "href=\"/ctx/briefings/b1\"");
        assertThat(html).doesNotContain(t.text("briefing.blocked-handlers.none"));
    }

    @Test
    void emptyListsShowTheirHintsAndErrorsTheirSummary() {
        String html = render(new BriefingHandlerBlocksView(frame(false), "/ctx/briefings/b1", List.of(), List.of(),
                List.of("SYN error")));

        assertThat(html).contains(t.text("briefing.blocked-handlers.none"),
                t.text("briefing.blocked-handlers.no-candidates"), "SYN error");
        assertThat(html).doesNotContain("name=\"_csrf\"");
    }
}
