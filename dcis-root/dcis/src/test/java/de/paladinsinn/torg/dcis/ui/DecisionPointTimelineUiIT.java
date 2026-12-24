/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.BoundingBox;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.dcis.DecisionPointTestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static de.paladinsinn.torg.core.test.ui.UiDevice.PHONE;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.HOME;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.OTHER;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The timeline of the decision points in a real browser (ADR-058, ADR-062, concept {@code accessability.adoc}): on a
 * desktop the entries sit on a horizontal axis without overlapping boxes, inside a scrollable region without a
 * background of its own, with one logo badge per distinct logo; each entry opens its detail page with the mouse and the
 * keyboard; on a phone the entries are stacked along a vertical axis and the page does not scroll sideways. The
 * decision points are synthetic and removed after each test.
 */
class DecisionPointTimelineUiIT extends DcisUiTestSupport {
    private static final String PATH = "/history/timeline";
    private static final String SYNTHETIC = "synthetic-faction";
    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");

    @Autowired
    private JdbcTemplate jdbc;

    private DecisionPointTestData data;
    private final List<UUID> points = new ArrayList<>();
    private UUID shared;

    @BeforeEach
    void setUp() {
        data = new DecisionPointTestData(jdbc);
        // Clusters of dates force higher levels; the spread over four months gives a timeline of weeks.
        String[] days = {"2026-01-05", "2026-01-05", "2026-01-06", "2026-01-07", "2026-02-10", "2026-02-11",
            "2026-03-20", "2026-04-28"};
        for (int index = 0; index < days.length; index++) {
            Instant target = Instant.parse(days[index] + "T12:00:00Z");
            points.add(index % 2 == 0
                    ? data.insert("SYN-UI timeline point " + index, START, target, true, HOME, OTHER)
                    : data.insert("SYN-UI timeline point " + index, START, target, true, OTHER));
        }
        shared = data.insert("SYN-UI timeline shared logo", START, Instant.parse("2026-03-01T12:00:00Z"), true, HOME,
                SYNTHETIC);
        points.add(shared);
    }

    @AfterEach
    void cleanUp() {
        data.cleanUp();
    }

    private static Locator entry(final Page page, final UUID id) {
        return page.locator(".dcis-timeline-entry[data-id='" + id + "']");
    }

    @Test
    void theDesktopShowsAHorizontalTimelineWithoutOverlappingBoxes() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, PATH);

        Locator timeline = page.locator(".dcis-timeline");
        assertThat(timeline).isVisible();
        assertThat(timeline.evaluate("element => getComputedStyle(element).backgroundColor"))
                .as("the timeline has no background of its own").isEqualTo("rgba(0, 0, 0, 0)");
        Locator region = page.locator(".dcis-timeline-scroll");
        assertThat(region).hasAttribute("role", "region");
        assertThat(region).hasAttribute("tabindex", "0");
        assertThat(page.locator(".dcis-timeline-axis")).hasAttribute("aria-hidden", "true");

        List<BoundingBox> boxes = new ArrayList<>();
        for (UUID id : points) {
            boxes.add(entry(page, id).locator(".dcis-timeline-box").boundingBox());
        }
        for (int first = 0; first < boxes.size(); first++) {
            for (int second = first + 1; second < boxes.size(); second++) {
                assertThat(overlap(boxes.get(first), boxes.get(second)))
                        .as("boxes %d and %d overlap", first, second).isFalse();
            }
        }
        // Horizontal: the last entry sits to the right of the first.
        assertThat(boxes.get(7).x).isGreaterThan(boxes.get(0).x);

        // One badge for the logo of the cosm that both factions share; it names both.
        Locator badges = entry(page, shared).locator("img.dcis-timeline-badge");
        assertThat(badges).hasCount(1);
        assertThat(badges.first()).hasAttribute("alt", java.util.regex.Pattern.compile("^Logo of .+, .+$"));
        assertThat(badges.first()).hasAttribute("title", badges.first().getAttribute("alt"));
        assertThat(entry(page, points.getFirst()).locator("img.dcis-timeline-badge")).hasCount(2);
        LayoutRules.assertNoHorizontalOverflow(page);
        screenshots().capture(page, "dcis", "decision-points", "timeline", "anonymous", DESKTOP);

        entry(page, points.getFirst()).locator(".dcis-timeline-box").click();
        page.waitForURL("**/history/" + points.getFirst());
    }

    @Test
    void theKeyboardOpensADecisionPoint() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, PATH);

        Locator link = entry(page, shared).locator(".dcis-timeline-box");
        assertThat(link).hasAttribute("aria-label", java.util.regex.Pattern.compile("^SYN-UI timeline shared logo, "));
        link.focus();
        page.keyboard().press("Enter");

        page.waitForURL("**/history/" + shared);
    }

    @Test
    void thePhoneShowsAVerticalTimelineWithoutSidewaysScrolling() {
        Page page = open(DcisPersonas.ANONYMOUS, PHONE, PATH);

        assertThat(page.locator(".dcis-timeline-axis")).isHidden();
        List<BoundingBox> boxes = new ArrayList<>();
        page.locator(".dcis-timeline-entry .dcis-timeline-box").all().forEach(box -> boxes.add(box.boundingBox()));
        assertThat(boxes).hasSizeGreaterThanOrEqualTo(points.size());
        for (int index = 1; index < boxes.size(); index++) {
            assertThat(boxes.get(index).y).as("entry %d lies below the one before", index)
                    .isGreaterThanOrEqualTo(boxes.get(index - 1).y + boxes.get(index - 1).height);
            assertThat(boxes.get(index).x).isEqualTo(boxes.get(0).x);
        }
        LayoutRules.assertNoHorizontalOverflow(page);
        screenshots().capture(page, "dcis", "decision-points", "timeline", "anonymous", PHONE);
    }

    private static boolean overlap(final BoundingBox a, final BoundingBox b) {
        return a.x < b.x + b.width && b.x < a.x + a.width && a.y < b.y + b.height && b.y < a.y + a.height;
    }
}
