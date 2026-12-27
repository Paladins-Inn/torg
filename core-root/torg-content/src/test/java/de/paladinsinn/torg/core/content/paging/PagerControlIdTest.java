/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.paging;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the shared pager {@code torg/paging/pager.jte} from its template source (ADR-054) and checks the ids of its
 * links (A11Y-18, WCAG 2.4.3): with {@code controlId}, every link has an id derived from it, so htmx keeps the focus on
 * the used link after a swap; without it, the pager renders no ids, as before.
 */
class PagerControlIdTest {
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-pager-test-classes"), ContentType.Html,
                PagerControlIdTest.class.getClassLoader());
    }

    private static String render(final Map<String, Object> extra) {
        Map<Integer, String> links = new LinkedHashMap<>();
        links.put(1, "/list?page=1");
        links.put(2, "/list?page=2");
        links.put(3, "/list?page=3");
        var parameters = new HashMap<String, Object>(Map.of(
                "page", 2, "pages", 3, "links", links,
                "label", "Pages", "firstLabel", "First", "previousLabel", "Previous", "nextLabel", "Next",
                "lastLabel", "Last", "pageLabel", "Page {0} of {1}"));
        parameters.put("firstUrl", "/list?page=1");
        parameters.put("previousUrl", "/list?page=1");
        parameters.put("nextUrl", "/list?page=3");
        parameters.put("lastUrl", "/list?page=3");
        parameters.putAll(extra);
        var output = new StringOutput();
        engine.render("torg/paging/pager.jte", parameters, output);
        return output.toString();
    }

    @Test
    void withAControlIdEveryLinkHasAnIdDerivedFromIt() {
        var html = render(Map.of("controlId", "results-pager", "hxTarget", "#results"));

        assertThat(html).contains("id=\"results-pager-first\"", "id=\"results-pager-previous\"",
                "id=\"results-pager-next\"", "id=\"results-pager-last\"", "id=\"results-pager-page-1\"",
                "id=\"results-pager-page-2\"", "id=\"results-pager-page-3\"");
        // The active page keeps its id, so the focus stays on it when it is the used link.
        assertThat(html).containsPattern("id=\"results-pager-page-2\" href=\"/list\\?page=2\" aria-current=\"page\"");
    }

    @Test
    void withoutAControlIdTheLinksHaveNoId() {
        var html = render(Map.of("hxTarget", "#results"));

        assertThat(html).doesNotContain("id=\"").contains("hx-get=\"/list?page=3\"");
    }
}
