/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.paging.PageSizeSelector;
import de.paladinsinn.torg.core.persistence.history.RevisionPage;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The selectable page size of the shared display of a history (ADR-054), rendered from the template source. */
class HistoryPageSizeTest {
    private static final HistoryTexts EN = HistoryTexts.forLocale(Locale.ENGLISH);
    private static final PageSize ALL = new PageSize(PageSize.ALL);

    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-history-page-size-test-classes"), ContentType.Html,
                HistoryPageSizeTest.class.getClassLoader());
    }

    private static String render(final HistoryView view) {
        StringOutput output = new StringOutput();
        engine.render(HistoryView.VIEW + ".jte", Map.of("view", view), output);
        return output.toString();
    }

    private static HistoryView view(final PageSizeSelector sizes) {
        return HistoryView.builder().id("syn-history").t(EN).url("/x/history").rows(List.of())
                .filter(new HistoryFilter(List.of(new HistoryOption("", "All types", true)), false, false))
                .paging(HistoryPaging.of(1, 1, page -> "?" + page).withSizes(sizes)).build();
    }

    private static HistoryView revisions(final PageSize size, final boolean requested, final long total) {
        return HistoryView.ofRevisions("syn-history", EN, "/entry/1/history", new RevisionPage(List.of(), total), 1, size,
                requested, Instant::toString, id -> null, revision -> true);
    }

    @Test
    void theSelectorShowsForASinglePageAndKeepsTheFilter() {
        String html = render(view(new PageSizeSelector(ALL, true, 40, Map.of("type", "private"))));

        assertThat(html).contains("id=\"syn-history-pager-size\"", "hx-get=\"/x/history\" hx-target=\"#syn-history\"",
                "hx-trigger=\"change\"", "<input type=\"hidden\" name=\"type\" value=\"private\">",
                "<option value=\"25\">25</option>", "<option value=\"all\" selected>All</option>", "Entries per page")
                .doesNotContain("<nav", "at most");
        assertThat(html).as("the filter keeps the chosen size")
                .contains("<input type=\"hidden\" name=\"size\" value=\"all\">");
    }

    @Test
    void theFilterCarriesNoSizeThatNobodyChose() {
        assertThat(render(view(new PageSizeSelector(PageSize.HISTORY, false, 40, Map.of()))))
                .contains("id=\"syn-history-pager-size\"").doesNotContain("name=\"size\" value");
    }

    @Test
    void aShortHistoryAndAFixedPageSizeHaveNoSelector() {
        assertThat(render(view(new PageSizeSelector(PageSize.HISTORY, false, 10, Map.of()))))
                .doesNotContain("syn-history-pager-size");
        assertThat(render(view(null))).doesNotContain("syn-history-pager-size");
    }

    @Test
    void aCutListSaysSo() {
        assertThat(render(revisions(ALL, true, 501))).contains("“All” shows at most 500 entries per page.",
                "aria-describedby=\"syn-history-pager-size-note\"", "id=\"syn-history-pager-size-note\"", "Page 1 of 2");
        assertThat(render(revisions(ALL, true, 500))).doesNotContain("at most", "-note");
    }

    @Test
    void theLinksOfTheRevisionsCarryAChosenSizeOnly() {
        var chosen = revisions(PageSize.LIST, true, 60);
        var fallback = revisions(PageSize.HISTORY, false, 60);

        assertThat(chosen.paging().pages()).isEqualTo(3);
        assertThat(chosen.paging().older()).isEqualTo("/entry/1/history?page=2&size=25");
        assertThat(fallback.paging().pages()).isEqualTo(6);
        assertThat(fallback.paging().older()).isEqualTo("/entry/1/history?page=2");
    }
}
