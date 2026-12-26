/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Response;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The role matrix of the briefings, debriefs, and reports (ADR-058): who finds them in the lists, who opens their
 * detail pages, who sees their edit controls, and who is led to the home page with the notification that a login is
 * needed.
 *
 * <p>The expected results come from the rules of the code ({@code BriefingVisibility}, {@code ReportVisibility},
 * {@code DebriefService}), {@code DcisSecurityConfig.PUBLIC_PAGES}, and the data-object pages
 * {@code _data-objects-briefings.adoc}, {@code _data-objects-debriefs.adoc}, {@code _data-objects-reports.adoc}, and
 * {@code _data-objects-commanders.adoc}. A briefing of a published mission is open to every signed-in user; a debrief
 * and a report are open to managers, the commander, and the handlers of an operative with a {@code CONFIRMED}
 * registration. The edit controls (the links to {@code .../edit}, the delete button of the confirmation dialog, and the
 * links to the forms for a new briefing, report, or debrief) belong to the commander and to the managers.</p>
 *
 * <p>There is a debrief list at {@code /debriefs}; a debrief is written from its briefing at
 * {@code /briefings/<id>/debrief/new}. The UI data has one briefing, debrief, and report, all with a confirmed
 * operative of handler A. This class adds a second briefing with debrief and report with a confirmed operative of
 * handler B, and a third briefing without a debrief, so that a handler who does not see the first entries still sees
 * known entries on the same page. The extra rows carry the id prefix of the UI data and are removed with it.</p>
 *
 * <p>The lists are paged and the other tests of the module may add entries: the lists are walked page by page. The
 * walk ({@link #walkListPages}) fails at its page cap. Every absence is checked after a known entry of the same page
 * became visible, and the locator of an absent control is the one that finds the control in the row of another
 * persona.</p>
 */
class CommanderActivitiesUiIT extends DcisUiTestSupport {
    private static final String BRIEFINGS = "/briefings";
    private static final String DEBRIEFS = "/debriefs";
    private static final String REPORTS = "/reports";
    private static final String OPERATIVE = "/operative/";
    private static final int OK = 200;
    private static final int SEE_OTHER = 303;
    private static final int FORBIDDEN = 403;

    /** The title links of the tiles of every list of the activities. */
    private static final String TILE_LINKS = ".dcis-tile-grid a.stretched-link";
    private static final String DELETE_BUTTON = "#dcis-main button[data-bs-target='#dcis-delete-modal']";
    /** The field that all three forms have: the form is shown, whatever the status of the page says. */
    private static final String FORM_FIELD = "#f-history-entry";
    private static final String TEAM_TAB = "#dcis-tab-team";
    private static final String HISTORY_TAB = "#dcis-tab-history";

    private static final String LOCATION = "SYN-UI-Table";
    private static final String OUTCOME = "Invented outcome of the UI tests.";

    /** The briefing with a confirmed operative of handler B and its debrief and report. */
    private static final UUID BRIEFING_B = UUID.fromString("9a000000-0000-4000-8004-000000000002");
    private static final String LOCATION_B = "SYN-UI-Table B";
    private static final UUID DEBRIEF_B = UUID.fromString("9a000000-0000-4000-8005-000000000002");
    private static final UUID REPORT_B = UUID.fromString("9a000000-0000-4000-8006-000000000002");
    private static final String REPORT_B_NAME = "SYN-UI-Report B";
    /** The briefing without a debrief, with a confirmed operative of handler A. */
    private static final UUID BRIEFING_WITHOUT_DEBRIEF = UUID.fromString("9a000000-0000-4000-8004-000000000003");
    private static final String LOCATION_WITHOUT_DEBRIEF = "SYN-UI-Table C";

    private static final String CREATED = "2026-01-01T00:00:00Z";

    @Value("${spring.security.oauth2.client.provider.sso.issuer-uri}")
    private String issuer;

    /** The three kinds of activities: the list, the entry of handler A, the entry of handler B, and the controls. */
    enum Kind {
        BRIEFING(BRIEFINGS, DcisUiData.BRIEFING, BRIEFING_B, BRIEFINGS + "/new"),
        DEBRIEF(DEBRIEFS, DcisUiData.DEBRIEF, DEBRIEF_B, null),
        REPORT(REPORTS, DcisUiData.REPORT, REPORT_B, REPORTS + "/new");

        private final String list;
        private final UUID first;
        private final UUID second;
        private final String createPath;

        Kind(final String list, final UUID first, final UUID second, final String createPath) {
            this.list = list;
            this.first = first;
            this.second = second;
            this.createPath = createPath;
        }

        String detail(final UUID id) {
            return list + "/" + id;
        }

        String edit(final UUID id) {
            return detail(id) + "/edit";
        }

        /** The known entry of the detail page of the first entry, so that an absent control is no empty page. */
        Locator known(final Page page) {
            return switch (this) {
                case BRIEFING -> page.locator("#dcis-main dl.dcis-facts").getByText(LOCATION,
                        new Locator.GetByTextOptions().setExact(true));
                case DEBRIEF -> page.locator("#dcis-main .dcis-text")
                        .filter(new Locator.FilterOptions().setHasText(OUTCOME));
                case REPORT -> page.locator("#dcis-main dl.dcis-facts").getByText(DcisUiData.REPORT_NAME,
                        new Locator.GetByTextOptions().setExact(true));
            };
        }

        Locator editLink(final Page page, final UUID id) {
            return page.locator("a[href$='" + edit(id) + "']");
        }

        Locator createLink(final Page page) {
            return page.locator("a[href$='" + createPath + "']");
        }
    }

    @BeforeAll
    static void insertFurtherActivities(@Autowired final JdbcTemplate jdbc) {
        // Removed with the UI data: every id starts with the prefix of the UI data.
        insertBriefing(jdbc, BRIEFING_B, "2026-02-08T18:00:00Z", LOCATION_B, DcisUiData.OPERATIVE_B1);
        jdbc.update("INSERT INTO dcis_debrief (id, version, created, modified, briefing_id, success, description)"
                        + " VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?)",
                DEBRIEF_B, CREATED, CREATED, BRIEFING_B, "SUCCESS", "Invented outcome B of the UI tests.");
        jdbc.update("INSERT INTO dcis_operative_debrief (debrief_id, operative_id, description, success)"
                + " VALUES (?, ?, ?, ?)", DEBRIEF_B, DcisUiData.OPERATIVE_B1, "Invented performance B.", "SUCCESS");
        jdbc.update("INSERT INTO dcis_report (id, version, created, modified, name, commander_profile_id, faction_slug,"
                        + " report_date, success) VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?,"
                        + " ?::timestamptz, ?)",
                REPORT_B, CREATED, CREATED, REPORT_B_NAME, DcisUiData.PROFILE_COMMANDER, DcisUiData.FACTION_SLUG,
                "2026-01-16T20:00:00Z", "SUCCESS");
        jdbc.update("INSERT INTO dcis_report_participant (report_id, operative_id, status, description, success)"
                + " VALUES (?, ?, ?, ?, ?)", REPORT_B, DcisUiData.OPERATIVE_B1, "CONFIRMED", "Invented performance B.",
                "SUCCESS");
        insertBriefing(jdbc, BRIEFING_WITHOUT_DEBRIEF, "2026-02-15T18:00:00Z", LOCATION_WITHOUT_DEBRIEF,
                DcisUiData.OPERATIVE_A1);
    }

    private static void insertBriefing(final JdbcTemplate jdbc, final UUID id, final String sessionDate,
                                       final String location, final UUID operative) {
        jdbc.update("INSERT INTO dcis_briefing (id, version, created, modified, mission_id, faction_slug,"
                        + " commander_profile_id, session_date, location)"
                        + " VALUES (?, 0, ?::timestamptz, ?::timestamptz, ?, ?, ?, ?::timestamptz, ?)",
                id, CREATED, CREATED, DcisUiData.MISSION, DcisUiData.FACTION_SLUG, DcisUiData.PROFILE_COMMANDER,
                sessionDate, location);
        jdbc.update("INSERT INTO dcis_briefing_participant (briefing_id, operative_id, status) VALUES (?, ?, ?)",
                id, operative, "CONFIRMED");
    }

    // ---- anonymous visitors ----

    static Stream<String> loginProtectedPaths() {
        return Stream.of(
                BRIEFINGS, BRIEFINGS + "/calendar", BRIEFINGS + "/new", Kind.BRIEFING.detail(DcisUiData.BRIEFING),
                Kind.BRIEFING.edit(DcisUiData.BRIEFING), BRIEFINGS + "/" + DcisUiData.BRIEFING + "/debrief/new",
                DEBRIEFS, Kind.DEBRIEF.detail(DcisUiData.DEBRIEF), Kind.DEBRIEF.edit(DcisUiData.DEBRIEF),
                REPORTS, REPORTS + "/new", Kind.REPORT.detail(DcisUiData.REPORT), Kind.REPORT.edit(DcisUiData.REPORT));
    }

    @ParameterizedTest(name = "anonymous: {0} leads to the home page with the login notice")
    @MethodSource("loginProtectedPaths")
    void anonymousGetsTheLoginNoticeOnTheHomePage(final String path) {
        // The landing page is public. The browser then asks for the protected page and watches where it is sent.
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/");
        List<String> requests = new ArrayList<>();
        page.onRequest(request -> requests.add(request.url()));

        Response response = page.navigate(url(path));

        // Briefings, debriefs, reports, and their forms are no public pages: the DCIS answers 303 and leads the visitor
        // to the home page with the notification login-required, which offers the login (web-home.adoc). The login
        // starts only when the visitor clicks it, so no request reaches the OIDC issuer.
        assertRedirectedToTheHomePage(response, path, LOGIN_REQUIRED_HOME);
        LayoutRules.assertVisible(page.locator(LOGIN_REQUIRED_NOTICE));
        LayoutRules.assertVisible(page.locator(LOGIN_REQUIRED_NOTICE + " a[href$='" + LOGIN_PATH + "']"));
        assertThat(requests).as("the requests of the browser").isNotEmpty()
                .noneMatch(request -> request.startsWith(issuer));
    }

    @ParameterizedTest(name = "commander gets the {0} without the login notice")
    @EnumSource(Kind.class)
    void signedInUserGetsNoLoginNotice(final Kind kind) {
        // The twin of the anonymous rows: the same locator finds no notification for a user who signed in.
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, kind.detail(kind.first));

        LayoutRules.assertVisible(kind.known(page));
        assertThat(page.url()).as("the final page").endsWith(kind.detail(kind.first));
        LayoutRules.assertAbsent(page.locator(LOGIN_REQUIRED_NOTICE));
    }

    // ---- commander ----

    @ParameterizedTest(name = "commander sees the {0} with its edit controls")
    @EnumSource(Kind.class)
    void commanderSeesOwnActivities(final Kind kind) {
        assertSeesBothInTheList(DcisPersonas.COMMANDER, kind);
        assertEditControls(DcisPersonas.COMMANDER, kind, true);
    }

    // ---- handlers ----

    @ParameterizedTest(name = "handler A sees the {0} of the operative without edit controls")
    @EnumSource(Kind.class)
    void handlerSeesParticipationOnly(final Kind kind) {
        Page list = open(DcisPersonas.HANDLER_A, DESKTOP, kind.list);
        List<String> links = listedLinks(list, kind.list);
        // The entry of the confirmed operative is the known entry of the list. A briefing of a published mission is
        // open to everybody who signed in; debrief and report of the operative of handler B are not.
        assertThat(links).as("the known entry of the list").anyMatch(link -> link.endsWith(kind.detail(kind.first)));
        assertThat(links.stream().anyMatch(link -> link.endsWith(kind.detail(kind.second))))
                .as("the %s of handler B is listed", kind).isEqualTo(kind == Kind.BRIEFING);
        if (kind.createPath != null) {
            LayoutRules.assertAbsent(kind.createLink(list));
        }

        assertEditControls(DcisPersonas.HANDLER_A, kind, false);
    }

    @Test
    void handlerSeesTheOperativeOnTheTeamOfTheBriefing() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, Kind.BRIEFING.detail(DcisUiData.BRIEFING));

        LayoutRules.assertVisible(Kind.BRIEFING.known(page));
        page.locator(TEAM_TAB).click();
        LayoutRules.assertVisible(participant(page, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME));
    }

    @Test
    void handlerSeesTheOperativeOnTheTeamOfTheReport() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, Kind.REPORT.detail(DcisUiData.REPORT));

        LayoutRules.assertVisible(Kind.REPORT.known(page));
        page.locator(TEAM_TAB).click();
        LayoutRules.assertVisible(participant(page, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME));
    }

    @Test
    void handlerSeesTheOperativeInTheDebrief() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, Kind.DEBRIEF.detail(DcisUiData.DEBRIEF));

        LayoutRules.assertVisible(Kind.DEBRIEF.known(page));
        LayoutRules.assertVisible(page.locator("#dcis-pane-details a[href$='" + OPERATIVE + DcisUiData.OPERATIVE_A1
                + "']").getByText(DcisUiData.OPERATIVE_A1_NAME));
    }

    static Stream<Arguments> debriefLinkOnTheBriefing() {
        return Stream.of(
                // The debrief is open to the commander, the managers, and the handlers of a confirmed operative.
                Arguments.of(DcisPersonas.COMMANDER, DcisUiData.BRIEFING, LOCATION, DcisUiData.DEBRIEF, true),
                Arguments.of(DcisPersonas.HANDLER_A, DcisUiData.BRIEFING, LOCATION, DcisUiData.DEBRIEF, true),
                Arguments.of(DcisPersonas.ADMIN, DcisUiData.BRIEFING, LOCATION, DcisUiData.DEBRIEF, true),
                Arguments.of(DcisPersonas.HANDLER_B, BRIEFING_B, LOCATION_B, DEBRIEF_B, true),
                // The briefing of a published mission is open to them, its debrief is not.
                Arguments.of(DcisPersonas.HANDLER_B, DcisUiData.BRIEFING, LOCATION, DcisUiData.DEBRIEF, false),
                Arguments.of(DcisPersonas.HANDLER_A, BRIEFING_B, LOCATION_B, DEBRIEF_B, false));
    }

    @ParameterizedTest(name = "{0}: debrief link on the briefing {2} shown = {4}")
    @MethodSource
    void debriefLinkOnTheBriefing(final Persona persona, final UUID briefing, final String location,
                                  final UUID debrief, final boolean expected) {
        Page page = open(persona, DESKTOP, BRIEFINGS + "/" + briefing);

        LayoutRules.assertVisible(page.locator("#dcis-main dl.dcis-facts")
                .getByText(location, new Locator.GetByTextOptions().setExact(true)));
        Locator link = page.locator("#dcis-pane-details a[href$='" + DEBRIEFS + "/" + debrief + "']");
        if (expected) {
            LayoutRules.assertVisible(link);
        } else {
            LayoutRules.assertAbsent(link);
        }
    }

    @ParameterizedTest(name = "handler B does not see the {0} of handler A")
    @EnumSource(value = Kind.class, names = {"DEBRIEF", "REPORT"})
    void handlerWithoutParticipationSeesNoDebriefAndReport(final Kind kind) {
        Page list = open(DcisPersonas.HANDLER_B, DESKTOP, kind.list);
        List<String> links = listedLinks(list, kind.list);

        // The entry of the confirmed operative of handler B is the known entry of the list.
        assertThat(links).as("the known entry of the list").anyMatch(link -> link.endsWith(kind.detail(kind.second)));
        assertThat(links).as("the entry of handler A").noneMatch(link -> link.endsWith(kind.detail(kind.first)));
    }

    @Test
    void handlerWithoutParticipationGetsNoDebrief() {
        Page page = open(DcisPersonas.HANDLER_B, DESKTOP, DEBRIEFS);

        Response response = page.navigate(url(Kind.DEBRIEF.detail(DcisUiData.DEBRIEF)));

        // A debrief that the user may not see leads to the home page with the notification not-found, like a missing
        // one: the DCIS answers 303, and the browser loads the home page (web-home.adoc).
        assertRedirectedToTheHomePage(response, Kind.DEBRIEF.detail(DcisUiData.DEBRIEF), NOT_FOUND_HOME);
        LayoutRules.assertVisible(page.locator(NOT_FOUND_NOTICE));
        LayoutRules.assertAbsent(Kind.DEBRIEF.known(page));
    }

    @Test
    void handlerWithoutParticipationGetsOnlyTheRegistrationPageOfTheReport() {
        Page page = open(DcisPersonas.HANDLER_B, DESKTOP, Kind.REPORT.detail(DcisUiData.REPORT));

        // The narrow page shows the basic data, and neither team, history, nor edit controls (ReportVisibility).
        LayoutRules.assertVisible(Kind.REPORT.known(page));
        LayoutRules.assertAbsent(page.locator(TEAM_TAB));
        LayoutRules.assertAbsent(page.locator(HISTORY_TAB));
        LayoutRules.assertAbsent(Kind.REPORT.editLink(page, DcisUiData.REPORT));
    }

    @Test
    void theTabsOfTheReportCanBeFound() {
        // The same locators find the tabs on the report of the commander: the absence check above is not vacuous.
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, Kind.REPORT.detail(DcisUiData.REPORT));

        LayoutRules.assertVisible(Kind.REPORT.known(page));
        LayoutRules.assertVisible(page.locator(TEAM_TAB));
        LayoutRules.assertVisible(page.locator(HISTORY_TAB));
    }

    // ---- managers ----

    @ParameterizedTest(name = "admin sees all {0}s with edit controls")
    @EnumSource(Kind.class)
    void adminSeesAll(final Kind kind) {
        assertSeesBothInTheList(DcisPersonas.ADMIN, kind);
        assertEditControls(DcisPersonas.ADMIN, kind, true);
    }

    static Stream<Arguments> otherManagers() {
        return Stream.of(DcisPersonas.ORGA, DcisPersonas.JUDGE)
                .flatMap(persona -> Stream.of(Kind.values()).map(kind -> Arguments.of(persona, kind)));
    }

    @ParameterizedTest(name = "{0} sees all {1}s with edit controls")
    @MethodSource("otherManagers")
    void orgaAndJudgeSeeAllLikeTheAdmin(final Persona persona, final Kind kind) {
        assertSeesBothInTheList(persona, kind);
        assertEditControls(persona, kind, true);
    }

    // ---- creating and editing ----

    static Stream<Arguments> debriefCreateControl() {
        return Stream.of(
                Arguments.of(DcisPersonas.COMMANDER, true),
                Arguments.of(DcisPersonas.ADMIN, true),
                Arguments.of(DcisPersonas.ORGA, true),
                Arguments.of(DcisPersonas.JUDGE, true),
                // Handler A has a confirmed operative on the briefing, and handler B reads it as a published mission.
                Arguments.of(DcisPersonas.HANDLER_A, false),
                Arguments.of(DcisPersonas.HANDLER_B, false));
    }

    @ParameterizedTest(name = "{0}: control to write the debrief shown = {1}")
    @MethodSource
    void debriefCreateControl(final Persona persona, final boolean expected) {
        Page page = open(persona, DESKTOP, BRIEFINGS + "/" + BRIEFING_WITHOUT_DEBRIEF);

        LayoutRules.assertVisible(page.locator("#dcis-main dl.dcis-facts")
                .getByText(LOCATION_WITHOUT_DEBRIEF, new Locator.GetByTextOptions().setExact(true)));
        Locator create = page.locator("a[href$='" + BRIEFINGS + "/" + BRIEFING_WITHOUT_DEBRIEF + "/debrief/new']");
        if (expected) {
            LayoutRules.assertVisible(create);
        } else {
            LayoutRules.assertAbsent(create);
        }
    }

    static Stream<Arguments> forms() {
        String briefing = Kind.BRIEFING.edit(DcisUiData.BRIEFING);
        String debrief = Kind.DEBRIEF.edit(DcisUiData.DEBRIEF);
        String report = Kind.REPORT.edit(DcisUiData.REPORT);
        String newDebrief = BRIEFINGS + "/" + BRIEFING_WITHOUT_DEBRIEF + "/debrief/new";
        return Stream.of(briefing, debrief, report, newDebrief, BRIEFINGS + "/new", REPORTS + "/new")
                .flatMap(path -> Stream.of(DcisPersonas.COMMANDER, DcisPersonas.ADMIN)
                        .map(persona -> Arguments.of(persona, path, OK)));
    }

    @ParameterizedTest(name = "{0}: {1} answers with {2}")
    @MethodSource("forms")
    void editingIsOpenToCommanderAndAdmin(final Persona persona, final String path, final int status) {
        Page page = open(persona, DESKTOP, BRIEFINGS);

        Response response = page.navigate(url(path));

        assertThat(response.status()).isEqualTo(status);
        LayoutRules.assertVisible(page.locator(FORM_FIELD));
    }

    static Stream<Arguments> deniedForms() {
        String briefing = Kind.BRIEFING.edit(DcisUiData.BRIEFING);
        String debrief = Kind.DEBRIEF.edit(DcisUiData.DEBRIEF);
        String report = Kind.REPORT.edit(DcisUiData.REPORT);
        String newDebrief = BRIEFINGS + "/" + BRIEFING_WITHOUT_DEBRIEF + "/debrief/new";
        return Stream.of(briefing, debrief, report, newDebrief)
                .map(path -> Arguments.of(DcisPersonas.HANDLER_A, path, FORBIDDEN));
    }

    @ParameterizedTest(name = "{0}: {1} answers with {2}")
    @MethodSource
    void deniedForms(final Persona persona, final String path, final int status) {
        Page page = open(persona, DESKTOP, BRIEFINGS);

        Response response = page.navigate(url(path));

        assertThat(response.status()).isEqualTo(status);
        LayoutRules.assertAbsent(page.locator(FORM_FIELD));
    }

    @ParameterizedTest(name = "{0} answers with an error")
    @ValueSource(strings = {BRIEFINGS + "/new", REPORTS + "/new"})
    void handlerCannotCreateBriefingsAndReports(final String path) {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, BRIEFINGS);

        Response response = page.navigate(url(path));

        assertThat(response.status()).isEqualTo(FORBIDDEN);
        LayoutRules.assertAbsent(page.locator(FORM_FIELD));
    }

    // ---- helpers ----

    private void assertSeesBothInTheList(final Persona persona, final Kind kind) {
        Page page = open(persona, DESKTOP, kind.list);

        List<String> links = listedLinks(page, kind.list);
        assertThat(links).as("%s lists the %s of handler A", persona.userName(), kind)
                .anyMatch(link -> link.endsWith(kind.detail(kind.first)));
        assertThat(links).as("%s lists the %s of handler B", persona.userName(), kind)
                .anyMatch(link -> link.endsWith(kind.detail(kind.second)));
        if (kind.createPath != null) {
            LayoutRules.assertVisible(kind.createLink(page));
        }
    }

    private void assertEditControls(final Persona persona, final Kind kind, final boolean expected) {
        Page page = open(persona, DESKTOP, kind.detail(kind.first));

        // The known entry first: the page is the detail page of the activity, so an absent control is not an empty page.
        LayoutRules.assertVisible(kind.known(page));
        Locator edit = kind.editLink(page, kind.first);
        Locator delete = page.locator(DELETE_BUTTON);
        if (expected) {
            LayoutRules.assertVisible(edit);
            LayoutRules.assertVisible(delete);
        } else {
            LayoutRules.assertAbsent(edit);
            LayoutRules.assertAbsent(delete);
        }
    }

    private static Locator participant(final Page page, final UUID operative, final String name) {
        return page.locator("#dcis-pane-team a.dcis-participant-tile[href$='" + OPERATIVE + operative + "']")
                .filter(new Locator.FilterOptions().setHasText(name));
    }

    /**
     * Walks the pages of a list and collects the title links of its tiles. The page that {@code open} loaded is
     * page 1.
     */
    private List<String> listedLinks(final Page page, final String listPath) {
        List<String> links = new ArrayList<>();
        walkListPages(page, listPath, TILE_LINKS, current -> {
            current.locator(TILE_LINKS).all().forEach(link -> links.add(link.getAttribute("href")));
            return true;
        });
        return links;
    }

    /**
     * Asserts the redirect of a page to the home page with a notification. The URL of the browser does not show the
     * parameter {@code notice} afterwards, because {@code dcis.js} removes it once the page shows the notification.
     */
    private void assertRedirectedToTheHomePage(final Response response, final String path, final String home) {
        Request requested = response.request().redirectedFrom();
        assertThat(requested).as("the request of %s", path).isNotNull();
        assertThat(requested.url()).isEqualTo(url(path));
        assertThat(requested.response().status()).as("the answer to %s", path).isEqualTo(SEE_OTHER);
        assertThat(response.url()).as("the final page").isEqualTo(url(home));
    }
}
