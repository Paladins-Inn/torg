/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the order of the tabs of the detail pages: the tab History is always the last tab. The test reads the template
 * source of every page below {@code dcis/pages} that declares tabs, so a new detail page with tabs is checked without
 * a change of this test.
 */
class DetailTabOrderTest {
    private static final Path PAGES = Path.of("src/main/jte/dcis/pages");
    private static final Pattern COMMENT = Pattern.compile("<%--.*?--%>", Pattern.DOTALL);
    private static final Pattern TAB = Pattern.compile("<button[^>]*?\\bid=\"dcis-tab-([a-z-]+)\"", Pattern.DOTALL);
    private static final String HISTORY = "history";

    /** The detail pages that have a History tab. */
    private static final Set<String> PAGES_WITH_HISTORY = Set.of("arbitrationDetail", "briefingDetail",
            "debriefDetail", "detail", "factionDetail", "missionDetail", "noteDetail", "reportDetail");

    private static List<String> tabs(final Path page) throws IOException {
        String source = COMMENT.matcher(Files.readString(page)).replaceAll("");
        List<String> tabs = new ArrayList<>();
        Matcher matcher = TAB.matcher(source);
        while (matcher.find()) {
            tabs.add(matcher.group(1));
        }
        return tabs;
    }

    private static String name(final Path page) {
        String file = page.getFileName().toString();
        return file.substring(0, file.length() - ".jte".length());
    }

    @Test
    void theHistoryIsTheLastTabOfEveryDetailPage() throws IOException {
        List<Path> pages;
        try (Stream<Path> files = Files.list(PAGES)) {
            pages = files.filter(file -> file.getFileName().toString().endsWith(".jte")).sorted().toList();
        }
        List<String> withHistory = new ArrayList<>();

        for (Path page : pages) {
            List<String> tabs = tabs(page);
            if (tabs.contains(HISTORY)) {
                withHistory.add(name(page));
                assertThat(tabs).as("tabs of %s", name(page)).startsWith("details").endsWith(HISTORY)
                        .doesNotHaveDuplicates();
                assertThat(tabs.indexOf(HISTORY)).as("position of the history in %s", name(page))
                        .isEqualTo(tabs.size() - 1);
            }
        }

        assertThat(withHistory).containsExactlyInAnyOrderElementsOf(PAGES_WITH_HISTORY);
    }

    @Test
    void theTabsOfTheDetailPagesKeepTheirOrder() throws IOException {
        assertThat(tabs(PAGES.resolve("missionDetail.jte"))).containsExactly("details", "briefings", "history");
        assertThat(tabs(PAGES.resolve("briefingDetail.jte"))).containsExactly("details", "team", "history");
        assertThat(tabs(PAGES.resolve("reportDetail.jte"))).containsExactly("details", "team", "history");
        assertThat(tabs(PAGES.resolve("noteDetail.jte"))).containsExactly("details", "reports", "history");
        assertThat(tabs(PAGES.resolve("detail.jte"))).containsExactly("details", "briefings", "history");
        assertThat(tabs(PAGES.resolve("debriefDetail.jte"))).containsExactly("details", "history");
        assertThat(tabs(PAGES.resolve("factionDetail.jte"))).containsExactly("details", "history");
        assertThat(tabs(PAGES.resolve("arbitrationDetail.jte"))).containsExactly("details", "history");
    }

    @Test
    void theDecisionPointDetailPageHasNoHistoryTab() throws IOException {
        assertThat(tabs(PAGES.resolve("decisionPointDetail.jte"))).doesNotContain(HISTORY)
                .startsWith("details");
    }
}
