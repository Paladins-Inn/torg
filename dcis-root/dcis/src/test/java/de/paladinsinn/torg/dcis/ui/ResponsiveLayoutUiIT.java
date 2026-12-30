/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.dcis.DecisionPointTestData;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_FROM;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_TO;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The layout of the DCIS pages on phone, tablet, and desktop (ADR-058): every documented page, as the persona who uses
 * it, on every {@link UiDevice}. The test checks DOM rules instead of images: the page does not scroll sideways, the
 * tiles of a list sit in as many columns as the grid of the style sheet allows at that width, and every visible field
 * of a form and its submit button lie inside the viewport. With the Maven profile {@code ui-screenshots}, each cell
 * also writes the screenshot of the page for the user documentation (to
 * {@code docs/modules/ROOT/images/dcis/<area>/<page>-<role>-<device>.png}); without it, no file is written.
 *
 * <p>The class adds {@value #EXTRA} more missions, briefings, debriefs, and reports with the ids of the UI data, so the
 * lists have more tiles than columns, and arbitrations that it removes after the last test. The decision point is
 * synthetic and removed after the last test too.</p>
 */
class ResponsiveLayoutUiIT extends DcisUiTestSupport {
    private static final int EXTRA = 6;
    private static final String CREATED = "2026-01-01T00:00:00Z";
    private static final String GRID = ".dcis-tile-grid";
    private static final String FIELDS = "#dcis-main form :is(input, select, textarea):not([type=hidden])"
            + ":not(.ts-hidden-accessible):not(.tomselected):not(.ts-control *)";
    private static final String SUBMIT = "#dcis-main form button[type=submit]";
    private static final String BAR = "#torg-system-information";
    /** The minimum widths of the tiles in {@code rem}, as in {@code dcis.css}: portrait, wide, and report grids. */
    private static final double PORTRAIT_REM = 9;
    private static final double WIDE_REM = 14;
    private static final double REPORT_REM = 12;
    private static final SystemInformationCaller ADMIN_CALLER = new SystemInformationCaller("ui-admin", true);

    private static UUID arbitration;
    private static UUID decisionPoint;
    private static DecisionPointTestData decisionPoints;

    @Autowired
    private SystemInformationCommand systemInformation;

    @BeforeAll
    static void insertMoreData(@Autowired final JdbcTemplate jdbc) {
        for (int number = 1; number <= EXTRA; number++) {
            insertCampaign(jdbc, number);
        }
        arbitration = id(0x9005, 1);
        for (int number = 1; number <= EXTRA; number++) {
            insertArbitration(jdbc, id(0x9005, number), number);
        }
        decisionPoints = new DecisionPointTestData(jdbc);
        decisionPoint = decisionPoints.insert("SYN-UI-Decision point", SEED_FROM, SEED_TO, true,
                DecisionPointTestData.HOME);
    }

    @AfterAll
    static void removeMoreData(@Autowired final JdbcTemplate jdbc) {
        decisionPoints.cleanUp();
        jdbc.update("DELETE FROM history_entry WHERE owner_id::text LIKE ?", DcisUiData.ID_PREFIX + "%");
        jdbc.update("DELETE FROM dcis_arbitration_party WHERE arbitration_id::text LIKE ?",
                DcisUiData.ID_PREFIX + "%");
        jdbc.update("DELETE FROM dcis_arbitration WHERE id::text LIKE ?", DcisUiData.ID_PREFIX + "%");
    }

    @BeforeEach
    @AfterEach
    void withdrawTheMessage() {
        systemInformation.withdraw(ADMIN_CALLER);
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource("cells")
    void thePageFitsTheDevice(final Cell cell, final UiDevice device) {
        if (cell.message()) {
            systemInformation.publish(new SystemInformationDraft(Map.of("en",
                    "SYN-UI-Maintenance **tonight** from 22:00 to 23:00.",
                    "de", "SYN-UI-Wartung heute Nacht von 22:00 bis 23:00 Uhr."), null, null), ADMIN_CALLER);
        }
        Page page = open(cell.persona(), device, cell.path().get());
        cell.prepare().accept(page);

        LayoutRules.assertNoHorizontalOverflow(page);
        switch (cell.kind()) {
            case LIST -> assertTiles(page, device);
            case FORM -> assertFormInsideViewport(page);
            case PAGE -> LayoutRules.assertVisible(page.locator("#dcis-main h1").first());
            case BAR -> {
                LayoutRules.assertInsideViewport(page.locator(BAR));
                assertThat(page.locator(BAR)).containsText("SYN-UI-Maintenance tonight");
            }
        }
        // Content that htmx loads, and the fade of a tab, are finished before the screenshot.
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "dcis", cell.area(), cell.page(), cell.role(), device);
    }

    static Stream<Arguments> cells() {
        return cases().stream().flatMap(cell -> Stream.of(UiDevice.values())
                .map(device -> Arguments.of(cell, device)));
    }

    private static List<Cell> cases() {
        Persona handler = DcisPersonas.HANDLER_A;
        Persona commander = DcisPersonas.COMMANDER;
        Persona orga = DcisPersonas.ORGA;
        Persona judge = DcisPersonas.JUDGE;
        Persona admin = DcisPersonas.ADMIN;
        Persona anonymous = DcisPersonas.ANONYMOUS;
        return List.of(
                list("operatives", "list", handler, "handler", () -> "/operative"),
                page("operatives", "detail", handler, "handler", () -> "/operative/" + DcisUiData.OPERATIVE_A1),
                form("operatives", "form", handler, "handler", () -> "/operative/new"),
                list("notes-to-operatives", "list", orga, "orga", () -> "/notes-to-operatives"),
                page("notes-to-operatives", "detail", orga, "orga",
                        () -> "/notes-to-operatives/" + DcisUiData.note(1)),
                form("notes-to-operatives", "form", orga, "orga", () -> "/notes-to-operatives/new"),
                list("notes-to-operatives", "list", handler, "handler", () -> "/notes-to-operatives"),
                page("notes-to-operatives", "detail", handler, "handler",
                        () -> "/notes-to-operatives/" + DcisUiData.note(1)),
                list("reports", "list", commander, "commander", () -> "/reports"),
                page("reports", "detail", commander, "commander", () -> "/reports/" + DcisUiData.REPORT),
                form("reports", "form", commander, "commander", () -> "/reports/new"),
                list("missions-briefings", "missions-list", orga, "orga", () -> "/missions"),
                page("missions-briefings", "mission-detail", orga, "orga", () -> "/missions/" + DcisUiData.MISSION),
                form("missions-briefings", "mission-form", orga, "orga", () -> "/missions/new"),
                list("missions-briefings", "briefings-list", commander, "commander", () -> "/briefings"),
                page("missions-briefings", "briefing-detail", commander, "commander",
                        () -> "/briefings/" + DcisUiData.BRIEFING),
                form("missions-briefings", "briefing-form", commander, "commander", () -> "/briefings/new"),
                list("missions-briefings", "debriefs-list", commander, "commander", () -> "/debriefs"),
                page("missions-briefings", "debrief-detail", commander, "commander",
                        () -> "/debriefs/" + DcisUiData.DEBRIEF),
                form("missions-briefings", "debrief-form", commander, "commander",
                        () -> "/briefings/" + DcisUiData.BRIEFING + "/debrief/new"),
                page("arbitrations", "list", judge, "judge", () -> "/arbitrations"),
                list("arbitrations", "tiles", judge, "judge", () -> "/arbitrations?view=tiles"),
                page("arbitrations", "detail", judge, "judge", () -> "/arbitrations/" + arbitration),
                form("arbitrations", "start-form", handler, "handler",
                        () -> "/arbitrations/new?type=DEBRIEF&id=" + DcisUiData.DEBRIEF),
                list("decision-points", "list", anonymous, "anonymous", () -> "/history"),
                page("decision-points", "detail", anonymous, "anonymous", () -> "/history/" + decisionPoint),
                new Cell("decision-points", "evaluation", anonymous, "anonymous",
                        () -> "/history/" + decisionPoint, Kind.PAGE, ResponsiveLayoutUiIT::showEvaluation,
                        false),
                page("decision-points", "timeline", anonymous, "anonymous", () -> "/history/timeline"),
                // The user profiles: the shared pages of torg-security in the DCIS layout (ADR-064).
                page("user-profiles", "detail", handler, "handler", () -> "/user-profile/me"),
                new Cell("user-profiles", "operatives-tab", handler, "handler", () -> "/user-profile/me", Kind.PAGE,
                        pageOf -> showProfileTab(pageOf, "operatives"), false),
                new Cell("user-profiles", "api-keys-tab", handler, "handler", () -> "/user-profile/me", Kind.PAGE,
                        pageOf -> showProfileTab(pageOf, "api-keys"), false),
                form("user-profiles", "edit-form", handler, "handler",
                        () -> "/user-profile/" + DcisUiData.PROFILE_HANDLER_A + "/edit"),
                form("campaign", "form", orga, "orga", () -> "/campaign"),
                page("factions", "detail", admin, "admin", () -> "/factions/" + DcisUiData.FACTION_SLUG),
                new Cell("system-information", "bar", anonymous, "anonymous", () -> "/operative", Kind.BAR,
                        pageOf -> { }, true),
                new Cell("system-information", "admin", admin, "admin", () -> "/admin/system-information", Kind.PAGE,
                        pageOf -> { }, true),
                new Cell("system-information", "form", admin, "admin", () -> "/admin/system-information/new",
                        Kind.FORM, pageOf -> { }, false));
    }

    private static Cell list(final String area, final String name, final Persona persona, final String role,
                             final Supplier<String> path) {
        return new Cell(area, name, persona, role, path, Kind.LIST, pageOf -> { }, false);
    }

    private static Cell page(final String area, final String name, final Persona persona, final String role,
                             final Supplier<String> path) {
        return new Cell(area, name, persona, role, path, Kind.PAGE, pageOf -> { }, false);
    }

    private static Cell form(final String area, final String name, final Persona persona, final String role,
                             final Supplier<String> path) {
        return new Cell(area, name, persona, role, path, Kind.FORM, pageOf -> { }, false);
    }

    private static void showTab(final Page page, final String tab) {
        page.locator("#dcis-tab-" + tab).click();
        // The pane fades in; the page is ready when the tab is active and the pane is shown.
        assertThat(page.locator("#dcis-tab-" + tab)).hasClass(Pattern.compile(".*\\bactive\\b.*"));
        assertThat(page.locator("#dcis-pane-" + tab)).hasClass(Pattern.compile(".*\\bshow\\b.*"));
    }

    /** A tab of the shared profile pages of torg-security (ADR-064), whose ids carry the prefix {@code torg-up-}. */
    private static void showProfileTab(final Page page, final String tab) {
        page.locator("#torg-up-tab-" + tab).click();
        // The pane fades in; the page is ready when the tab is active and the pane is shown.
        assertThat(page.locator("#torg-up-tab-" + tab)).hasClass(Pattern.compile(".*\\bactive\\b.*"));
        assertThat(page.locator("#torg-up-pane-" + tab)).hasClass(Pattern.compile(".*\\bshow\\b.*"));
    }

    private static void showEvaluation(final Page page) {
        showTab(page, "evaluation");
        LayoutRules.assertVisible(page.locator("#dcis-pane-evaluation svg[role='img']").first());
    }

    /**
     * Asserts the tiles of the first grid of the page: the page has more tiles than one row holds on the device, and
     * the tiles sit in the columns that the minimum width of the grid allows (the phone holds one column of the wide
     * and report grids).
     */
    private static void assertTiles(final Page page, final UiDevice device) {
        Locator grid = page.locator(GRID).first();
        Locator tiles = grid.locator(".dcis-tile");
        LayoutRules.assertVisible(tiles.first());
        int columns = expectedColumns(grid, (int) tiles.count());
        if (device == UiDevice.PHONE && !grid.getAttribute("class").equals("dcis-tile-grid")) {
            assertThat(columns).as("the phone shows one column of wide tiles").isEqualTo(1);
        }
        LayoutRules.assertColumns(tiles, columns);
    }

    private static int expectedColumns(final Locator grid, final int tiles) {
        List<?> measures = (List<?>) grid.evaluate("g => { const s = getComputedStyle(g);"
                + " return [g.clientWidth, parseFloat(s.columnGap),"
                + " parseFloat(getComputedStyle(document.documentElement).fontSize)]; }");
        double width = ((Number) measures.get(0)).doubleValue();
        double gap = ((Number) measures.get(1)).doubleValue();
        double rem = ((Number) measures.get(2)).doubleValue();
        String classes = grid.getAttribute("class");
        double minimum = (classes.contains("dcis-tile-grid-wide") ? WIDE_REM
                : classes.contains("dcis-report-grid") ? REPORT_REM : PORTRAIT_REM) * rem;
        int fitting = Math.max(1, (int) Math.floor((width + gap) / (minimum + gap)));
        return Math.min(tiles, fitting);
    }

    private static void assertFormInsideViewport(final Page page) {
        Locator fields = page.locator(FIELDS);
        int checked = 0;
        for (Locator field : fields.all()) {
            if (field.isVisible()) {
                LayoutRules.assertInsideViewport(field);
                checked++;
            }
        }
        assertThat(checked).as("the form has visible fields").isPositive();
        Locator submit = page.locator(SUBMIT).last();
        LayoutRules.assertInsideViewport(submit);
        // A searchable select box (ADR-034) hides its own control; its wrapper is what the user sees.
        for (Locator wrapper : page.locator("#dcis-main form .ts-wrapper").all()) {
            LayoutRules.assertInsideViewport(wrapper);
        }
    }

    private static void insertCampaign(final JdbcTemplate jdbc, final int number) {
        UUID mission = id(0x9004, number);
        UUID briefing = id(0x9001, number);
        jdbc.update("INSERT INTO dcis_mission (id, version, created, modified, name, description, start_date, period,"
                        + " published, success_criteria, good_success_criteria, outstanding_success_criteria)"
                        + " VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?::timestamptz, ?, true, ?, ?, ?)",
                mission, CREATED, CREATED, "SYN-UI-Mission %d".formatted(number), "Invented mission of the UI tests.",
                CREATED, "P100Y", "Invented success.", "Invented good success.", "Invented outstanding success.");
        jdbc.update("INSERT INTO dcis_mission_faction (mission_id, faction_slug) VALUES (?, ?)", mission,
                DcisUiData.FACTION_SLUG);
        jdbc.update("INSERT INTO dcis_briefing (id, version, created, modified, mission_id, faction_slug,"
                        + " commander_profile_id, session_date, location)"
                        + " VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?, ?::timestamptz, ?)",
                briefing, CREATED, CREATED, mission, DcisUiData.FACTION_SLUG, DcisUiData.PROFILE_COMMANDER,
                "2026-02-%02dT18:00:00Z".formatted(number), "SYN-UI-Table %d".formatted(number));
        jdbc.update("INSERT INTO dcis_debrief (id, version, created, modified, briefing_id, success, description)"
                        + " VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?)",
                id(0x9002, number), CREATED, CREATED, briefing, "GOOD", "Invented outcome of the UI tests.");
        jdbc.update("INSERT INTO dcis_report (id, version, created, modified, name, commander_profile_id, faction_slug,"
                        + " report_date, success) VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?,"
                        + " ?::timestamptz, ?)",
                id(0x9003, number), CREATED, CREATED, "SYN-UI-Report %d".formatted(number),
                DcisUiData.PROFILE_COMMANDER, DcisUiData.FACTION_SLUG, "2026-01-%02dT20:00:00Z".formatted(number),
                "SUCCESS");
    }

    private static void insertArbitration(final JdbcTemplate jdbc, final UUID id, final int number) {
        jdbc.update("INSERT INTO dcis_arbitration (id, version, created, modified, name, subject_type, subject_id,"
                        + " claim, started_by_profile_id) VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?, ?, ?)",
                id, CREATED, CREATED, "SYN-UI-Arbitration %d".formatted(number), "DEBRIEF", DcisUiData.DEBRIEF,
                "SYN-UI claim about the debrief.", DcisUiData.PROFILE_HANDLER_A);
        jdbc.update("INSERT INTO dcis_arbitration_party (arbitration_id, profile_id, role) VALUES (?, ?, ?)", id,
                DcisUiData.PROFILE_HANDLER_A, "CLAIMANT");
    }

    private static UUID id(final int group, final int number) {
        return UUID.fromString(DcisUiData.ID_PREFIX + "0000-4000-%04x-%012d".formatted(group, number));
    }

    /** What the cell checks on its page. */
    private enum Kind {
        /** A list: the tiles sit in the columns of the grid. */
        LIST,
        /** A detail page: the heading is visible and the page does not overflow. */
        PAGE,
        /** A form: the visible fields and the submit button lie inside the viewport. */
        FORM,
        /** A page with the bar of the system information: the bar lies inside the viewport. */
        BAR
    }

    /**
     * One page of the matrix.
     *
     * @param area    the area of the screenshot path.
     * @param page    the page name of the screenshot path.
     * @param persona who opens the page.
     * @param role    the role of the persona in the screenshot path.
     * @param path    the path of the page, read when the test runs, because it may hold a generated id.
     * @param kind    the rules that apply.
     * @param prepare what the test does on the page before it checks it, for example opening a tab.
     * @param message whether a system information is published while the page is open.
     */
    private record Cell(String area, String page, Persona persona, String role, Supplier<String> path, Kind kind,
                        Consumer<Page> prepare, boolean message) {
        @Override
        public String toString() {
            return area + "/" + page + "-" + role;
        }
    }
}
