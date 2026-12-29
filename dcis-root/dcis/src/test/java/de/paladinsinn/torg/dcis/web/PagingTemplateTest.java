/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.PageSizeChoice;
import de.paladinsinn.torg.dcis.web.model.Paging;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The pager fragment of the DCIS lists with the page-size selector (ADR-054): the options, the active size, the list
 * state of the form, unique ids for two pagers on one page, and the note for the cut choice "all".
 */
class PagingTemplateTest {
    private static final PageSizeChoice NOTHING = PageSizeChoice.NONE;

    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);
    private final MessageLocalizer t = TestLocalizer.create();

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    private String render(final Paging paging, final String target) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("paging", paging);
        parameters.put("t", t);
        parameters.put("hxTarget", target);
        parameters.put("hxPushUrl", target != null);
        StringOutput output = new StringOutput();
        engine.render("dcis/fragments/paging.jte", parameters, output);
        return output.toString();
    }

    private static Paging paging(final int size, final long total, final PageSizeChoice choice) {
        return Paging.of(new Page<>(List.of(), 0, size, total), number -> "/dcis/missions?q=syn&page=" + number,
                choice);
    }

    @Test
    void aFullPageListOffersTheSelectorWithAllSizes() {
        String html = render(paging(25, 120, NOTHING), null);

        assertThat(html).contains("name=\"size\"", "Entries per page", "<option value=\"10\"", "<option value=\"150\"",
                        "<option value=\"all\"")
                .contains(">All</option>")
                .contains("<option value=\"25\" selected>")
                .contains("action=\"/dcis/missions\"", "<input type=\"hidden\" name=\"q\" value=\"syn\">")
                .contains(">Apply</button>").doesNotContain("<noscript>")
                .doesNotContain("name=\"page\"", "hx-get=\"/dcis/missions\"");
    }

    @Test
    void aSinglePageListStillOffersTheSelectorSoTheReaderCanReturnFromAll() {
        String html = render(paging(500, 40, new PageSizeChoice(new PageSize("all"), true)), null);

        assertThat(html).contains("<option value=\"all\" selected>").doesNotContain("pagination");
    }

    @Test
    void aShortListOffersNoSelector() {
        String html = render(paging(25, 10, NOTHING), null);

        assertThat(html).doesNotContain("name=\"size\"").contains("Page 1 of 1");
    }

    @Test
    void aListWithAFixedPageSizeOffersNoSelector() {
        String html = render(Paging.of(new Page<>(List.of(), 0, 25, 120), number -> "/x?page=" + number), null);

        assertThat(html).doesNotContain("name=\"size\"");
    }

    @Test
    void anHtmxPagerSendsTheFormToItsTargetAndKeepsUniqueIds() {
        String first = render(paging(25, 120, NOTHING), "#dcis-activities");
        String second = render(paging(25, 120, NOTHING), "#dcis-history");

        assertThat(first).contains("id=\"dcis-activities-pager-size\"", "for=\"dcis-activities-pager-size\"",
                "hx-get=\"/dcis/missions\"", "hx-target=\"#dcis-activities\"", "hx-trigger=\"change\"",
                "<noscript>");
        assertThat(first).doesNotContain("dcis-history-pager-size");
        assertThat(second).contains("id=\"dcis-history-pager-size\"").doesNotContain("dcis-activities-pager-size");
    }

    @Test
    void aPlainPagerHasAnIdOfItsOwn() {
        assertThat(render(paging(25, 120, NOTHING), null)).contains("id=\"page-size\"");
    }

    @Test
    void theCutChoiceAllShowsTheNoteAfterTheSummary() {
        Paging capped = paging(PageSize.MAX_LIMIT, 700, new PageSizeChoice(new PageSize("all"), true));

        assertThat(render(capped, null)).contains("All shows at most 500 entries on a page.")
                .contains("<option value=\"all\" selected>");
        assertThat(render(paging(PageSize.MAX_LIMIT, 400, new PageSizeChoice(new PageSize("all"), true)), null))
                .doesNotContain("shows at most");
    }

    @Test
    void theLinksCarryTheChoiceOfAnAnonymousReader() {
        String html = render(Paging.of(new Page<>(List.of(), 0, 50, 200),
                number -> "/dcis/missions?page=" + number, new PageSizeChoice(new PageSize("50"), true)), null);

        assertThat(html).contains("href=\"/dcis/missions?page=2&amp;size=50\"");
    }
}
