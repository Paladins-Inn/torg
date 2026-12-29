/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.paging;

import de.paladinsinn.torg.core.application.paging.PageSize;
import gg.jte.Content;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The page-size selector of the shared pager {@code torg/paging/pager.jte} (ADR-054): with a single page, with and without
 * HTMX, with several pagers on a page, with the note of a cut list, and below the history of the system information.
 */
class PagerPageSizeTest {
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-pager-page-size-test-classes"), ContentType.Html,
                PagerPageSizeTest.class.getClassLoader());
    }

    private static String render(final String template, final Map<String, Object> parameters) {
        var output = new StringOutput();
        engine.render(template, parameters, output);
        return output.toString();
    }

    /** A pager of a list whose entries fit on one page. */
    private static String pager(final Map<String, Object> extra) {
        Map<String, String> sizes = new LinkedHashMap<>();
        PageSize.VALUES.forEach(value -> sizes.put(value, PageSize.ALL.equals(value) ? "All" : value));
        var parameters = new HashMap<String, Object>(Map.of("page", 1, "pages", 1, "links", Map.of(1, "/list?page=1"),
                "navigation", false, "label", "Pages", "firstLabel", "First", "previousLabel", "Previous", "nextLabel",
                "Next", "lastLabel", "Last", "pageLabel", "Page {0} of {1}"));
        parameters.putAll(Map.of("sizeOptions", sizes, "selectedSize", "all", "sizeAction", "/list", "stateParams",
                List.of(Map.entry("q", "a <b>"), Map.entry("view", "tiles")), "sizeLabel", "Entries per page",
                "applyLabel", "Apply"));
        parameters.putAll(extra);
        return render("torg/paging/pager.jte", parameters);
    }

    @Test
    void theSelectorShowsForASinglePageAndKeepsTheState() {
        String html = pager(Map.of());

        assertThat(html).contains("action=\"/list\" method=\"get\"", "name=\"q\" value=\"a &lt;b>\"",
                "name=\"view\" value=\"tiles\"", "<option value=\"10\">10</option>",
                "<option value=\"all\" selected>All</option>").doesNotContain("<nav", "aria-describedby", "-note");
    }

    @Test
    void withoutHtmxTheButtonAlwaysShows() {
        assertThat(pager(Map.of())).contains("</i>Apply</button>").doesNotContain("<noscript>", "hx-");
    }

    @Test
    void withHtmxTheChoiceSendsTheFormAndTheButtonNeedsNoScript() {
        String html = pager(Map.of("hxTarget", "#results", "hxSwap", "outerHTML", "hxPushUrl", true));

        assertThat(html).contains("hx-get=\"/list\" hx-target=\"#results\" hx-swap=\"outerHTML\" hx-push-url=\"true\"",
                "hx-trigger=\"change\"").containsPattern("<noscript>\\s*<button type=\"submit\"");
    }

    @Test
    void theIdOfTheSelectFollowsTheControlId() {
        assertThat(pager(Map.of("controlId", "first-pager"))).contains("for=\"first-pager-size\"",
                "<select id=\"first-pager-size\"");
        assertThat(pager(Map.of("controlId", "second-pager", "sizeId", "own-size"))).contains("for=\"own-size\"",
                "<select id=\"own-size\"").doesNotContain("second-pager-size");
        assertThat(pager(Map.of())).contains("<select id=\"page-size\"");
    }

    @Test
    void theNoteOfACutListDescribesTheSelector() {
        assertThat(pager(Map.of("controlId", "syn", "sizeNote", "All shows at most 500 entries per page.")))
                .contains("aria-describedby=\"syn-size-note\"",
                        "id=\"syn-size-note\">All shows at most 500 entries per page.");
    }

    @Test
    void theHistoryOfTheSystemInformationShowsTheSelectorOfItsPager() {
        Content pager = output -> output.writeContent(pager(Map.of()));
        Function<String, String> text = key -> key;

        assertThat(render("torg/system-information/history.jte", Map.of("rows", List.of(), "text", text, "pager", pager)))
                .contains("<select id=\"page-size\"");
    }
}
