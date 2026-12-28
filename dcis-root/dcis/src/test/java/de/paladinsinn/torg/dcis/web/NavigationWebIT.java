/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * The navigation and the title bars of the pages (ADR-020): the order and the content of the sidebar, the logo that
 * leads to the home page, and the buttons of a title that sit right-aligned in {@code dcis-page-actions}.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class NavigationWebIT {
    private static final String MISSION = "30000000-0000-4000-8000-000000000001";
    private static final String BRIEFING = "40000000-0000-4000-8000-000000000001";
    private static final String NOTE = "60000000-0000-4000-8000-000000000001";
    private static final String ACTIONS = "dcis-page-actions";
    private static final String SIDEBAR_END = "</aside>";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin profileLogin;

    private MockMvc mvc;
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
    }

    private RequestPostProcessor login(final String name, final String... roles) {
        return users.get(name).login(roles);
    }

    private String page(final String path, final RequestPostProcessor user) throws Exception {
        var response = mvc.perform(get(path).with(user)).andReturn().getResponse();
        assertThat(response.getStatus()).as(path).isEqualTo(HttpStatus.OK.value());
        return response.getContentAsString();
    }

    private String anonymous(final String path) throws Exception {
        var response = mvc.perform(get(path)).andReturn().getResponse();
        assertThat(response.getStatus()).as(path).isEqualTo(HttpStatus.OK.value());
        return response.getContentAsString();
    }

    private static String sidebar(final String html) {
        int start = html.indexOf("<aside");
        return html.substring(start, html.indexOf(SIDEBAR_END, start));
    }

    private static List<String> hrefs(final String sidebar) {
        return Pattern.compile("class=\"nav-link[^\"]*\" href=\"([^\"]*)\"").matcher(sidebar)
                .results().map(match -> match.group(1)).toList();
    }

    @Test
    void theSidebarOfASignedInUserHasOneEntryForEachListInTheAgreedOrder() throws Exception {
        String html = page("/operative", login("nav-orga", "ORGA"));

        assertThat(hrefs(sidebar(html))).containsExactly("/notes-to-operatives", "/missions", "/history",
                "/briefings", "/operative", "/factions", "/user-profile", "/arbitrations");
        // The own profile is a button below the lists, not an entry of the navigation (ADR-024).
        assertThat(sidebar(html)).contains("id=\"dcis-own-profile\" href=\"/user-profile/me\"");
    }

    @Test
    void theSidebarDropsTheEntriesOfDebriefsReportsAndTheCreatePages() throws Exception {
        String sidebar = sidebar(page("/operative", login("nav-orga", "ORGA")));

        assertThat(sidebar).doesNotContain("href=\"/debriefs\"", "href=\"/reports\"", "/operative/new",
                "/factions/new", "/briefings/calendar", "/missions/new");
    }

    @Test
    void theSidebarOfAnAnonymousVisitorHasNoBriefingsAndNoNotes() throws Exception {
        String html = anonymous("/missions");

        assertThat(hrefs(sidebar(html))).containsExactly("/missions", "/history", "/operative", "/factions",
                "/user-profile");
    }

    @Test
    void theFooterLinksTheConfiguredSystemStatusInANewTab() throws Exception {
        String html = anonymous("/missions");

        // The address comes from dcis.status-url of the test configuration, a synthetic one.
        assertThat(html).contains("href=\"https://status.example.test/synthetic\" target=\"_blank\""
                        + " rel=\"noopener noreferrer\"")
                .contains("System Status<span class=\"visually-hidden\"> (opens in a new tab)</span>");
    }

    @Test
    void theLogoLeadsToTheHomePageOnTheTopBarAndInTheSidebar() throws Exception {
        String html = anonymous("/missions");

        assertThat(html).contains("class=\"dcis-brand\" href=\"/\"")
                .contains("class=\"dcis-brand d-none d-lg-flex mb-3\" href=\"/\"");
    }

    @Test
    void theCreateButtonOfEveryListSitsRightAlignedInTheTitle() throws Exception {
        RequestPostProcessor orga = login("nav-orga", "ORGA");

        for (String[] list : new String[][] {
                {"/operative", "/operative/new"}, {"/missions", "/missions/new"}, {"/briefings", "/briefings/new"},
                {"/factions", "/factions/new"}, {"/notes-to-operatives", "/notes-to-operatives/new"},
                {"/reports", "/reports/new"}}) {
            assertThat(titleActions(page(list[0], orga))).as(list[0]).contains("href=\"" + list[1] + "\"");
        }
    }

    @Test
    void theCalendarButtonOfTheBriefingListAndTheListButtonOfTheCalendarSitInTheActions() throws Exception {
        RequestPostProcessor orga = login("nav-orga", "ORGA");

        assertThat(titleActions(page("/briefings", orga))).contains("href=\"/briefings/calendar\"");
        assertThat(titleActions(page("/briefings/calendar", orga))).contains("href=\"/briefings\"");
    }

    @Test
    void theHistoryButtonOfEveryFormSitsRightAlignedInTheTitle() throws Exception {
        RequestPostProcessor orga = login("nav-orga", "ORGA");

        for (String path : List.of("/missions/" + MISSION + "/edit", "/briefings/" + BRIEFING + "/edit",
                "/factions/delphi-council/edit", "/notes-to-operatives/" + NOTE + "/edit")) {
            assertThat(titleActions(page(path, orga))).as(path).contains("hx-get=\"" + path.replace("/edit", "")
                    + "/history\"");
        }
    }

    @Test
    void theUserProfileListKeepsItsViewSwitchInTheActions() throws Exception {
        // The shared list of torg-security has its own title bar (torg-up-page-header, torg-up-page-actions).
        assertThat(titleActions(anonymous("/user-profile"), "torg-up-page-header", "torg-up-page-actions"))
                .contains("btn-group");
    }

    /**
     * The actions of the title bar: the content of the {@code dcis-page-actions} container, which has to be a child of
     * the {@code dcis-page-header}.
     */
    private static String titleActions(final String html) {
        return titleActions(html, "dcis-page-header", ACTIONS);
    }

    /**
     * The actions of a title bar: the content of the actions container, which has to be a child of the title bar.
     */
    private static String titleActions(final String html, final String headerClass, final String actionsClass) {
        int header = html.indexOf(headerClass);
        assertThat(header).as("title bar").isPositive();
        String bar = block(html, html.lastIndexOf("<div", header));
        int actions = bar.indexOf(actionsClass);
        assertThat(actions).as("page actions in the title bar").isPositive();
        assertThat(bar.substring(0, actions)).contains("</h1>");
        return block(bar, bar.lastIndexOf("<div", actions));
    }

    /** The element that opens with the {@code <div} at the position, up to its closing tag. */
    private static String block(final String html, final int start) {
        Matcher tags = Pattern.compile("<div\\b|</div>").matcher(html);
        int depth = 0;
        tags.region(start, html.length());
        while (tags.find()) {
            depth += tags.group().equals("</div>") ? -1 : 1;
            if (depth == 0) {
                return html.substring(start, tags.end());
            }
        }
        throw new AssertionError("Unbalanced markup");
    }
}
