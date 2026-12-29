/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.dcis.DecisionPointTestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static de.paladinsinn.torg.core.test.ui.UiDevice.PHONE;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.HOME;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_FROM;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_TO;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The decision points in a real browser (ADR-058, ADR-062, concept {@code accessability.adoc}): the tabs, the two pie
 * charts of the evaluation as accessible images with their tables, the filter of the rows that swaps the list in place
 * with HTMX, and the layout on a phone. The decision points are synthetic and removed after each test.
 */
class DecisionPointUiIT extends DcisUiTestSupport {
    private static final String CHARTS = "#dcis-pane-evaluation svg[role='img']";

    @Autowired
    private JdbcTemplate jdbc;

    private DecisionPointTestData data;

    @BeforeEach
    void setUp() {
        data = new DecisionPointTestData(jdbc);
    }

    @AfterEach
    void cleanUp() {
        data.cleanUp();
    }

    @Test
    void anonymousVisitorsSeeTheChartsAndTablesOfARatedDecisionPoint() {
        UUID rated = data.insert("SYN-UI rated point", SEED_FROM, SEED_TO, true, HOME);
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/history/" + rated);

        assertThat(page.locator("#dcis-tab-rows")).hasCount(0);
        assertThat(page.locator("#dcis-tab-reports")).hasCount(0);
        page.locator("#dcis-tab-evaluation").click();

        Locator charts = page.locator(CHARTS);
        assertThat(charts).hasCount(2);
        assertThat(charts.first()).isVisible();
        assertThat(charts.first()).hasAttribute("aria-labelledby", "dcis-chart-debriefs-" + rated + "-title dcis-chart-debriefs-"
                + rated + "-desc");
        assertThat(charts.first().locator("title")).hasText("Results of the debriefs of the missions");
        assertThat(charts.first().locator("desc")).containsText("%");
        // Every slice has its percentage and its count as text and a pattern besides its colour.
        assertThat(charts.first().locator(".dcis-pie-label text").first()).containsText("(");
        assertThat(charts.first().locator("pattern").first()).isAttached();
        assertThat(charts.nth(1).locator("title")).hasText("Results of the reports");
        // The missions without result are a row of the table only.
        assertThat(page.locator("table[data-chart='debriefs'] tr[data-key='without-result']")).isVisible();
        assertThat(charts.first().locator("[data-key='without-result']")).hasCount(0);
        assertThat(page.locator("table[data-chart='reports'] tr[data-key='total']")).isVisible();

        page.locator("#dcis-tab-missions").click();
        assertThat(page.locator("#dcis-dp-missions")).containsText(DecisionPointTestData.SEED_MISSION);
        screenshots().capture(page, "dcis", "decision-points", "evaluation", "anonymous", DESKTOP);
    }

    @Test
    void judgesFilterTheRowsInPlace() {
        UUID unrated = data.insert("SYN-UI judged point", SEED_FROM, SEED_TO, false, HOME);
        Page page = open(DcisPersonas.JUDGE, DESKTOP, "/history/" + unrated);

        page.locator("#dcis-tab-rows").click();
        Locator rows = page.locator("#dcis-dp-rows");
        assertThat(rows.locator("tbody tr[data-outcome='good']").first()).isVisible();
        String url = page.url();

        rows.locator("#dcis-dp-rows-source").selectOption("report");
        rows.locator("button[type='submit']").click();

        assertThat(page.locator("#dcis-dp-rows tbody tr[data-outcome='failed']").first()).isVisible();
        assertThat(page.locator("#dcis-dp-rows tbody tr[data-outcome='good']")).hasCount(0);
        assertThat(page.url()).as("the filter swaps the list in place").isEqualTo(url);

        page.locator("#dcis-tab-operatives").click();
        assertThat(page.locator("#dcis-dp-operatives")).containsText("Outstanding success");
    }

    @Test
    void theDetailPageFitsAPhone() {
        UUID rated = data.insert("SYN-UI phone point", SEED_FROM, SEED_TO, true, HOME);
        Page page = open(DcisPersonas.ANONYMOUS, PHONE, "/history/" + rated);

        page.locator("#dcis-tab-evaluation").click();
        assertThat(page.locator(CHARTS).first()).isVisible();
        LayoutRules.assertNoHorizontalOverflow(page);
        Page list = open(DcisPersonas.ANONYMOUS, PHONE, "/history");
        assertThat(list.locator(".dcis-decision-point-tile").first()).isVisible();
        LayoutRules.assertNoHorizontalOverflow(list);
        assertThat(list.locator(".dcis-sidebar a[href$='/history']")).hasCount(1);
    }

    /**
     * On a phone, an organiser reads the long text that the rating publishes before the button. A text that changed
     * meanwhile is shown and refuses the rating; the input stays, and the next click rates.
     */
    @Test
    void onAPhoneTheRatingShowsTheTextThatItPublishes() {
        UUID due = data.insert("SYN-UI due point", SEED_FROM, SEED_TO, false, HOME);
        Page page = open(DcisPersonas.ORGA, PHONE, "/history/" + due + "/rate");
        Locator story = page.locator("#dcis-rating-story");
        Locator submit = page.locator("#dcis-main form button[type=submit]");

        assertThat(story.locator("h2").first()).hasText("The rating publishes this story");
        assertThat(story).containsText("The invented world of SYN-UI due point changes.");
        assertThat(story.boundingBox().y).isLessThan(submit.boundingBox().y);
        LayoutRules.assertInsideViewport(story);
        LayoutRules.assertNoHorizontalOverflow(page);

        jdbc.update("update dcis_decision_point set long_text = ? where id = ?",
                "SYN new text.\n\n* first line\n* second line", due);
        page.locator("#f-xp-" + HOME).fill("4");
        page.locator("#f-history-entry").fill("SYN kept entry");
        submit.click();

        assertThat(page.locator("#dcis-main [role=alert]").first()).containsText("Read the new text below");
        assertThat(story).containsText("second line");
        assertThat(page.locator("#f-xp-" + HOME)).hasValue("4");
        assertThat(page.locator("#f-history-entry")).hasValue("SYN kept entry");
        assertThat(jdbc.queryForObject("select rated is null from dcis_decision_point where id = ?", Boolean.class,
                due)).isTrue();

        // The browser sends the line breaks of the text as CR LF.
        submit.click();
        page.waitForURL("**/history/" + due);
        assertThat(jdbc.queryForObject("select rated is not null from dcis_decision_point where id = ?", Boolean.class,
                due)).isTrue();
    }
}
