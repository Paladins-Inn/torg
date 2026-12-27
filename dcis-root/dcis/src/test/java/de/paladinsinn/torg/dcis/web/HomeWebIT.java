/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import org.assertj.core.api.Condition;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The home page with the persistence of the test data (ADR-043, ADR-054): it is public, shows the synthetic article
 * {@code home} of {@code dcis-data-test}, the active notes to operatives, and the briefings with open places of the
 * faction of the session. Only signed in visitors see the location of a briefing, and the details need a login. A
 * page that needs a login or does not exist leads to the home page, which names the reason (notification). Each
 * test creates a published mission, a briefing ten days ahead, and an active note in the seed faction, and deletes
 * them again.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class HomeWebIT {
    private static final String FACTION = "delphi-council";
    private static final String LOCATION = "Invented home table";
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));
    private static final DateTimeFormatter FIELD = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private MissionCommand missions;
    @Autowired
    private NoteToOperativesCommand notes;
    @Autowired
    private UserProfileLogin profileLogin;

    private MockMvc mvc;
    private TestUserProfiles.Users users;
    private String missionName;
    private String noteName;
    private String missionId;
    private String briefingId;
    private String noteId;
    private String briefingMonth;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        missionName = "Invented home mission " + suffix;
        noteName = "Invented home notice " + suffix;
        LocalDateTime now = LocalDateTime.now(ZONE);
        LocalDateTime briefingDate = now.plusDays(10);
        briefingMonth = briefingDate.getYear() + "-" + String.format("%02d", briefingDate.getMonthValue());

        missionId = idOf(mvc.perform(post("/missions/new").with(login("home-orga", "ORGA")).with(csrf())
                        .param("name", missionName).param("description", "Made up.")
                        .param("start", now.minusDays(1).format(FIELD)).param("period", "P3M")
                        .param("published", "true").param("successCriteria", "One")
                        .param("goodSuccessCriteria", "Two").param("outstandingSuccessCriteria", "Three")
                        .param("factions", FACTION))
                .andExpect(status().isSeeOther())
                .andReturn());
        briefingId = idOf(mvc.perform(post("/briefings/new").with(login("home-commander", "COMMANDER")).with(csrf())
                        .param("mission", missionId).param("faction", FACTION)
                        .param("date", briefingDate.format(FIELD))
                        .param("hour", String.format("%02d", briefingDate.getHour()))
                        .param("minute", String.format("%02d", briefingDate.getMinute() / 5 * 5))
                        .param("timeZone", ZONE.getId()).param("location", LOCATION)
                        .param("maxOperatives", "5").param("reservedPlaces", "1"))
                .andExpect(status().isSeeOther())
                .andReturn());
        noteId = idOf(mvc.perform(post("/notes-to-operatives/new").with(login("home-orga", "ORGA")).with(csrf())
                        .param("name", noteName).param("factions", FACTION).param("description", "Heard at the docks")
                        .param("internalNote", "Invented internal plan")
                        .param("publishDate", now.minusDays(1).format(FIELD))
                        .param("start", now.minusDays(1).format(FIELD)).param("period", "P1M")
                        .param("historyEntry", ""))
                .andExpect(status().isSeeOther())
                .andReturn());
    }

    @AfterEach
    void tearDown() throws Exception {
        mvc.perform(post("/briefings/" + briefingId + "/delete").with(login("home-commander", "COMMANDER"))
                .with(csrf())).andExpect(status().isSeeOther());
        notes.delete(null, UUID.fromString(noteId), ORGA);
        missions.delete(null, UUID.fromString(missionId), ORGA);
    }

    private RequestPostProcessor login(final String name, final String... roles) {
        return users.get(name).login(roles);
    }

    private static String idOf(final MvcResult result) {
        String url = result.getResponse().getRedirectedUrl();
        return url.substring(url.lastIndexOf('/') + 1);
    }

    @Test
    void anonymousVisitorsSeeTheArticleAndBothListsButNoLocation() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(header().string("Vary", containsString("HX-Request")))
                .andExpect(content().string(containsString("Synthetic Home")))
                .andExpect(content().string(containsString("Synthetic welcome text")))
                .andExpect(content().string(containsString(noteName)))
                .andExpect(content().string(containsString("href=\"/notes-to-operatives/" + noteId + "\"")))
                .andExpect(content().string(containsString(missionName)))
                .andExpect(content().string(containsString("href=\"/briefings/" + briefingId + "\"")))
                .andExpect(content().string(containsString("Log in to read the notes")))
                .andExpect(content().string(not(containsString(LOCATION))))
                // the internal note of the notice is no part of the teaser
                .andExpect(content().string(not(containsString("Invented internal plan"))));
    }

    @Test
    void signedInVisitorsSeeTheLocationOfTheBriefings() throws Exception {
        mvc.perform(get("/").with(login("home-player", "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(missionName)))
                .andExpect(content().string(containsString(LOCATION)))
                .andExpect(content().string(not(containsString("Log in to read the notes"))));
    }

    @Test
    void theDetailsOfTheEntriesNeedALogin() throws Exception {
        mvc.perform(get("/briefings/" + briefingId)).andExpect(Notices.loginRequired());
        mvc.perform(get("/notes-to-operatives/" + noteId)).andExpect(Notices.loginRequired());
        mvc.perform(get("/briefings/" + briefingId).with(login("home-player", "PLAYER")))
                .andExpect(status().isOk());
    }

    /** Matches the content of the toast container only, so the rest of the page cannot satisfy the matcher. */
    private static ResultMatcher toastContainer(final Matcher<String> matcher) {
        return result -> {
            String html = result.getResponse().getContentAsString();
            int start = html.indexOf("id=\"dcis-toast-container\"");
            assertThat(start).isGreaterThanOrEqualTo(0);
            assertThat(html.substring(start, html.indexOf("<main", start))).is(new Condition<>(matcher::matches,
                    "matches " + matcher));
        };
    }

    @Test
    void theHomePageNamesTheReasonOfARedirect() throws Exception {
        mvc.perform(get("/").queryParam("notice", "login-required"))
                .andExpect(status().isOk())
                .andExpect(toastContainer(containsString("data-torg-toast-code=\"login-required\"")))
                .andExpect(toastContainer(containsString("You need to log in to open this page.")))
                .andExpect(toastContainer(containsString("class=\"toast show torg-toast torg-toast-info")))
                .andExpect(toastContainer(containsString("btn btn-sm btn-light fw-semibold\" href=\"/oauth2/authorization/sso\"")));
        mvc.perform(get("/").queryParam("notice", "not-found").with(login("home-player", "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(toastContainer(containsString("data-torg-toast-code=\"not-found\"")))
                .andExpect(toastContainer(containsString("The page you asked for does not exist.")))
                // the language switch does not carry the notification on
                .andExpect(content().string(not(containsString("name=\"notice\""))));
        mvc.perform(get("/").queryParam("notice", "<b>free text</b>"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-torg-toast-code"))))
                .andExpect(content().string(not(containsString("free text"))));
    }

    @Test
    void anUnknownPageLeadsToTheHomePageButResourcesAndTheApiKeepTheirStatus() throws Exception {
        mvc.perform(get("/no-such-page").with(login("home-player", "PLAYER"))).andExpect(Notices.notFound());
        mvc.perform(get("/no-such-page").with(login("home-player", "PLAYER")).header("HX-Request", "true"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("HX-Trigger", "{\"dcis-notice\":{\"code\":\"not-found\"}}"))
                .andExpect(header().doesNotExist("HX-Redirect"));
        mvc.perform(get("/articles/no-such-article").header("HX-Request", "true"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("HX-Trigger", "{\"dcis-notice\":{\"code\":\"not-found\"}}"))
                .andExpect(header().doesNotExist("HX-Redirect"));
        // pages that are not public ask for the login first, also unknown ones
        mvc.perform(get("/no-such-page")).andExpect(Notices.loginRequired());
        mvc.perform(get("/briefings").header("HX-Request", "true"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("HX-Redirect", "/?notice=login-required"));
        mvc.perform(get("/js/no-such-script.js")).andExpect(status().isNotFound());
        mvc.perform(get("/js/no-such-script.js").with(login("home-player", "PLAYER")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/favicon.ico")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/operative/" + UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(get("/api/no-such-resource")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/no-such-endpoint")).andExpect(status().is4xxClientError());
    }

    @Test
    void aMissingPageLeadsBackToTheLastPageAndShowsTheToastThere() throws Exception {
        String lastPage = "http://localhost/briefings?mine=true&notice=not-found";
        // an unknown path and an unknown object give the identical answer: no existence leak
        mvc.perform(get("/no-such-page").with(login("home-player", "PLAYER")).header("Referer", lastPage))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/briefings?mine=true&notice=not-found"));
        mvc.perform(get("/briefings/" + UUID.randomUUID()).with(login("home-player", "PLAYER"))
                        .header("Referer", lastPage))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/briefings?mine=true&notice=not-found"));
        mvc.perform(get("/briefings").queryParam("mine", "true").queryParam("notice", "not-found")
                        .with(login("home-player", "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-torg-toast-code=\"not-found\"")));
        // another site, the failing page itself, and HTMX lead to the home page
        mvc.perform(get("/no-such-page").with(login("home-player", "PLAYER"))
                        .header("Referer", "https://evil.example.invalid/briefings"))
                .andExpect(Notices.notFound());
        mvc.perform(get("/no-such-page").with(login("home-player", "PLAYER"))
                        .header("Referer", "http://localhost/no-such-page"))
                .andExpect(Notices.notFound());
        mvc.perform(get("/no-such-page").with(login("home-player", "PLAYER")).header("HX-Request", "true")
                        .header("Referer", lastPage))
                .andExpect(status().isNotFound())
                .andExpect(header().string("HX-Trigger", "{\"dcis-notice\":{\"code\":\"not-found\"}}"))
                .andExpect(header().doesNotExist("HX-Redirect"));
    }

    @Test
    void theFactionSwitchChangesTheLists() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/faction").session(session).param("faction", "other-faction").param("returnTo", "/"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/"));

        mvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(noteName))))
                .andExpect(content().string(not(containsString(missionName))));
    }

    @Test
    void theBriefingsSwitchToTheCalendarAndHtmxSwapsThemAlone() throws Exception {
        mvc.perform(get("/").queryParam("view", "calendar").queryParam("month", briefingMonth))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<html")))
                .andExpect(content().string(containsString("dcis-calendar")))
                .andExpect(content().string(containsString("href=\"/briefings/" + briefingId + "\"")));
        mvc.perform(get("/").header("HX-Request", "true").queryParam("view", "calendar")
                        .queryParam("month", briefingMonth))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<html"))))
                .andExpect(content().string(containsString("id=\"dcis-home-briefings\"")))
                .andExpect(content().string(containsString("href=\"/briefings/" + briefingId + "\"")));
        mvc.perform(get("/").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<html"))))
                .andExpect(content().string(containsString("id=\"dcis-home-briefings\"")))
                .andExpect(content().string(containsString("href=\"/?view=calendar\"")))
                .andExpect(content().string(containsString(missionName)));
    }
}
