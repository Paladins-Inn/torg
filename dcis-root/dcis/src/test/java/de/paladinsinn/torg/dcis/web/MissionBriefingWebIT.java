/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles.TestUser;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The pages of missions, briefings, debriefs, and commanders with the persistence of the test data (ADR-043): public
 * missions, the login for everything else, the life cycle of a mission, a briefing with the registration of an operative
 * of another handler, the debrief, the History tabs, the calendar, and the briefings of an operative and a commander.
 * The test data holds one mission (public, two factions), one briefing of the commander {@code test-commander}, and
 * the operatives of two handlers; objects the tests create are deleted again.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class MissionBriefingWebIT {
    private static final String MISSION_ID = "30000000-0000-4000-8000-000000000001";
    private static final String BRIEFING_ID = "40000000-0000-4000-8000-000000000001";
    private static final Pattern LOCATION_ID = Pattern.compile("/(?:missions|briefings|debriefs)/([0-9a-f-]{36})");
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private MissionCommand missions;
    @Autowired
    private OperativeCommand operatives;
    @Autowired
    private OperativeQuery operativeQuery;
    @Autowired
    private BriefingQuery briefingQuery;
    @Autowired
    private UserProfileLogin profileLogin;

    private MockMvc mvc;
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
        // The Missions tab of a profile needs the role COMMANDER on the profile itself, not only in the token.
        users.withRoles("it-commander", "COMMANDER");
    }

    /** The user with a stored user profile (ADR-056). */
    private TestUser user(final String name) {
        return users.get(name);
    }

    private RequestPostProcessor login(final String name, final String... roles) {
        return user(name).login(roles);
    }

    /** The page of the commander: the Missions tab of the user profile (ADR-056). */
    private String commanderPage(final String name) {
        return "/user-profile/" + user(name).profileId() + "?tab=briefings";
    }

    /** The briefings of the commander: the fragment that the Missions tab of the user profile loads. */
    private String commanderBriefings(final String name) {
        return "/user-profile/" + user(name).profileId() + "/briefings";
    }

    private static String idOf(final MvcResult result) {
        Matcher matcher = LOCATION_ID.matcher(result.getResponse().getHeader("Location"));
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private Operative operative(final String faction, final String owner, final String name) {
        return operatives.save(faction, operativeQuery.newOperative(faction, user(owner).profileId()).toBuilder()
                .name(name).occupation("Realm Runner").description("Invented operative.").build(),
                user(owner).caller("PLAYER"));
    }

    @Test
    void anonymousVisitorsReadPublishedMissionsOnly() throws Exception {
        MvcResult result = mvc.perform(get("/missions"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SYN Mission")))
                .andExpect(content().string(not(containsString("/missions/new"))))
                .andReturn();
        assertThat(result.getRequest().getSession(false)).isNull();

        mvc.perform(get("/missions/" + MISSION_ID))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Invented mission for tests.")))
                .andExpect(content().string(containsString("hx-get=\"/missions/" + MISSION_ID + "/history\"")))
                .andExpect(content().string(not(containsString("dcis-tab-briefings"))))
                .andExpect(content().string(not(containsString("/edit"))));
        mvc.perform(get("/missions/" + MISSION_ID + "/history"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-history\"")));
        mvc.perform(get("/missions/30000000-0000-4000-8000-0000000000ff")).andExpect(Notices.notFound());
    }

    @Test
    void everythingButTheMissionsNeedsALogin() throws Exception {
        for (String path : new String[] {"/briefings", "/briefings/calendar", "/briefings/" + BRIEFING_ID,
                "/debriefs", "/user-profile/" + TestUserProfiles.COMMANDER + "/briefings",
                "/user-profile/" + TestUserProfiles.COMMANDER + "/reports", "/user-profile/me", "/missions/new",
                "/missions/" + MISSION_ID + "/briefings", "/operative/" + TestUserProfiles.COMMANDER + "/briefings"}) {
            mvc.perform(get(path)).andExpect(Notices.loginRequired());
        }
        mvc.perform(post("/missions/" + MISSION_ID + "/delete").with(csrf())).andExpect(Notices.loginRequired());
    }

    @Test
    void orgaRunsTheLifeCycleOfAMission() throws Exception {
        mvc.perform(get("/missions/new").with(login("it-orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"periodMonths\"")))
                .andExpect(content().string(containsString("name=\"factions\"")));
        mvc.perform(post("/missions/new").with(login("it-orga", "ORGA")).with(csrf())
                        .param("name", "Invented Mission").param("start", "not-a-date").param("period", "P1X"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("alert-danger")));

        MvcResult created = mvc.perform(post("/missions/new").with(login("it-orga", "ORGA")).with(csrf())
                        .param("name", "Invented Mission").param("description", "Made up.")
                        .param("start", "2027-01-15").param("period", "P2M").param("published", "true")
                        .param("successCriteria", "One").param("goodSuccessCriteria", "Two")
                        .param("outstandingSuccessCriteria", "Three").param("factions", "delphi-council")
                        .param("historyEntry", ""))
                .andExpect(status().isSeeOther())
                .andReturn();
        String id = idOf(created);
        try {
            mvc.perform(get("/missions/" + id).with(login("it-orga", "ORGA")))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Invented Mission")))
                    .andExpect(content().string(containsString("/missions/" + id + "/edit")))
                    .andExpect(content().string(containsString("/briefings/new?mission=" + id)))
                    .andExpect(content().string(containsString("name=\"_csrf\"")));
            mvc.perform(get("/missions/" + id + "/edit").with(login("it-orga", "ORGA")))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("value=\"2027-01-15\"")))
                    .andExpect(content().string(containsString("name=\"version\"")));
            mvc.perform(post("/missions/" + id + "/edit").with(login("it-orga", "ORGA")).with(csrf())
                            .param("version", "0").param("name", "Invented Mission II").param("description", "Made up.")
                            .param("start", "2027-01-15").param("period", "P2M").param("published", "true")
                            .param("successCriteria", "One").param("goodSuccessCriteria", "Two")
                            .param("outstandingSuccessCriteria", "Three").param("factions", "delphi-council"))
                    .andExpect(status().isSeeOther());
            mvc.perform(post("/missions/" + id + "/assign-factions").with(login("it-orga", "ORGA")).with(csrf())
                            .param("factions", "other-faction"))
                    .andExpect(status().isSeeOther());
            mvc.perform(get("/missions").with(login("it-orga", "ORGA")).queryParam("q", "Invented Mission II"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Invented Mission II")));

            mvc.perform(post("/missions/" + id + "/delete").with(login("it-orga", "ORGA")).with(csrf()))
                    .andExpect(status().isSeeOther());
            mvc.perform(get("/missions/" + id)).andExpect(Notices.notFound());
            mvc.perform(get("/missions/" + id).with(login("it-orga", "ORGA")))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("/restore")));
            mvc.perform(get("/missions").with(login("it-orga", "ORGA")).queryParam("includeDeleted", "true"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("/restore")));
            mvc.perform(post("/missions/" + id + "/restore").with(login("it-orga", "ORGA")).with(csrf()))
                    .andExpect(status().isSeeOther());
            mvc.perform(get("/missions/" + id)).andExpect(status().isOk());
        } finally {
            missions.delete(null, java.util.UUID.fromString(id), ORGA);
        }
    }

    @Test
    void aPlayerNeitherCreatesNorEditsMissions() throws Exception {
        mvc.perform(get("/missions/new").with(login("test-player-a", "PLAYER"))).andExpect(status().isForbidden());
        mvc.perform(get("/missions/" + MISSION_ID + "/edit").with(login("test-player-a", "PLAYER")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/missions/" + MISSION_ID + "/edit").with(login("test-player-a", "PLAYER")).with(csrf())
                        .param("name", "x"))
                .andExpect(status().isForbidden());
    }

    @Test
    void theCommanderRunsABriefingFromRegistrationToDebrief() throws Exception {
        // The synthetic mission runs from 2026-01-01 for three months; a briefing must lie before its end.
        MvcResult created = mvc.perform(post("/briefings/new").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("mission", MISSION_ID).param("faction", "delphi-council")
                        .param("date", "2026-02-01").param("hour", "19").param("minute", "00").param("timeZone", "UTC").param("location", "Invented table 9")
                        .param("maxOperatives", "5").param("reservedPlaces", "0"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String id = idOf(created);
        String briefing = "/briefings/" + id;
        String home = operative("delphi-council", "it-player-a", "Ita Home").getId().toString();
        String guest = operative("other-faction", "it-player-b", "Ivo Guest").getId().toString();

        mvc.perform(post("/briefings/new").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("mission", "no-id").param("faction", "delphi-council").param("date", "x"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(get("/briefings/new").queryParam("mission", MISSION_ID).with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SYN Mission")));
        mvc.perform(get("/briefings/new").with(login("test-player-a", "PLAYER"))).andExpect(status().isForbidden());

        mvc.perform(get(briefing).with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Invented table 9")))
                .andExpect(content().string(containsString(briefing + "/edit")))
                .andExpect(content().string(containsString("/debrief/new")))
                .andExpect(content().string(containsString(commanderPage("it-commander"))));
        mvc.perform(get(briefing + "/edit").with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Changing the faction")));
        mvc.perform(post(briefing + "/edit").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("version", "0").param("faction", "delphi-council").param("date", "2026-02-01").param("hour", "19").param("minute", "30").param("timeZone", "UTC")
                        .param("location", "Invented table 10")
                        .param("maxOperatives", "5").param("reservedPlaces", "0"))
                .andExpect(status().isSeeOther());

        // handlers register their operatives; the briefing is open to them because the mission is published
        mvc.perform(post(briefing + "/register").with(login("it-player-a", "PLAYER")).with(csrf())
                        .param("operative", home))
                .andExpect(status().isSeeOther());
        mvc.perform(post(briefing + "/register").with(login("it-player-b", "PLAYER")).with(csrf())
                        .param("operative", guest))
                .andExpect(status().isSeeOther());
        mvc.perform(post(briefing + "/register").with(login("it-player-a", "PLAYER")).with(csrf())
                        .param("operative", "no-id"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(get(briefing).with(login("it-player-a", "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ita Home")));

        mvc.perform(get(briefing).with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ivo Guest")))
                .andExpect(content().string(containsString("name=\"acknowledged\"")));
        mvc.perform(post(briefing + "/confirm").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("operative", guest))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("alert-danger")));
        mvc.perform(post(briefing + "/confirm").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("operative", guest).param("acknowledged", "true"))
                .andExpect(status().isSeeOther());
        mvc.perform(post(briefing + "/confirm").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("operative", home))
                .andExpect(status().isSeeOther());
        mvc.perform(post(briefing + "/decline").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("operative", guest))
                .andExpect(status().isSeeOther());
        mvc.perform(post(briefing + "/unregister").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("operative", guest))
                .andExpect(status().isSeeOther());
        // a handler reads the briefing of a published mission and can register more operatives
        mvc.perform(get(briefing).with(login("it-player-b", "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"operative\"")))
                .andExpect(content().string(containsString("dcis-tab-history")));
        mvc.perform(get("/operative/" + home + "/briefings").with(login("it-player-a", "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-activities\"")))
                .andExpect(content().string(containsString(briefing)));
        mvc.perform(get("/operative/" + home).with(login("it-player-a", "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-get=\"/operative/" + home + "/briefings\"")));
        // every list of briefings switches to its calendar: the operative, the mission, and the commander
        mvc.perform(get("/operative/" + home + "/briefings").with(login("it-player-a", "PLAYER")))
                .andExpect(content().string(containsString("href=\"/operative/" + home + "/briefings?view=calendar\"")));
        mvc.perform(get("/operative/" + home + "/briefings").with(login("it-player-a", "PLAYER"))
                        .queryParam("view", "calendar").queryParam("month", "2026-02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-activities\"")))
                .andExpect(content().string(containsString("dcis-calendar")))
                .andExpect(content().string(containsString(briefing)))
                .andExpect(content().string(containsString("month=2026-03")))
                .andExpect(content().string(not(containsString("<html"))));
        mvc.perform(get("/operative/" + home + "/briefings").with(login("it-player-a", "PLAYER"))
                        .queryParam("view", "calendar").queryParam("month", "2026-04"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(briefing))));
        mvc.perform(get("/missions/" + MISSION_ID).with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-mission-briefings\"")))
                .andExpect(content().string(containsString("hx-get=\"/missions/" + MISSION_ID
                        + "/briefings?view=calendar\"")))
                .andExpect(content().string(containsString(briefing)));
        mvc.perform(get("/missions/" + MISSION_ID + "/briefings").with(login("it-commander", "COMMANDER"))
                        .queryParam("view", "calendar").queryParam("month", "2026-02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-mission-briefings\"")))
                .andExpect(content().string(containsString("aria-current=\"page\"")))
                .andExpect(content().string(containsString(briefing)))
                .andExpect(content().string(not(containsString("<html"))));
        mvc.perform(get("/missions/" + MISSION_ID + "/briefings").with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("dcis-tile-grid")))
                .andExpect(content().string(containsString(briefing)));
        mvc.perform(get(commanderBriefings("it-commander")).with(login("it-commander", "COMMANDER"))
                        .queryParam("view", "calendar").queryParam("month", "2026-02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-commander-briefings\"")))
                .andExpect(content().string(containsString(briefing)));
        mvc.perform(get(commanderBriefings("it-commander")).with(login("test-player-a", "PLAYER"))
                        .queryParam("view", "calendar"))
                .andExpect(Notices.notFound());
        mvc.perform(get("/operative/" + home).queryParam("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("dcis-tab-briefings"))));
        // an unknown action is an unknown page: it leads to the home page, which names the reason
        mvc.perform(post(briefing + "/unknown-action").with(login("it-commander", "COMMANDER")).with(csrf()))
                .andExpect(Notices.notFound());

        mvc.perform(get(briefing + "/debrief/new").with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"success\"")));
        MvcResult debrief = mvc.perform(post(briefing + "/debrief/new").with(login("it-commander", "COMMANDER"))
                        .with(csrf()).param("success", "good").param("description", "It went well.")
                        .param("success." + home, "outstanding").param("description." + home, "Shone."))
                .andExpect(status().isSeeOther())
                .andReturn();
        String debriefId = idOf(debrief);
        mvc.perform(get("/debriefs/" + debriefId).with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("It went well.")));
        mvc.perform(get("/debriefs/" + debriefId + "/edit").with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk());
        mvc.perform(get("/debriefs").with(login("it-commander", "COMMANDER"))).andExpect(status().isOk());
        mvc.perform(get("/debriefs/" + debriefId + "/history").with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-history\"")));
        mvc.perform(post("/debriefs/" + debriefId + "/delete").with(login("it-commander", "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/debriefs"));

        mvc.perform(get(briefing + "/history").with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-history\"")));
        mvc.perform(get("/briefings").with(login("it-commander", "COMMANDER")).queryParam("mine", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(briefing)));
        mvc.perform(get("/briefings/calendar").with(login("it-commander", "COMMANDER")).queryParam("month", "2026-02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(briefing)));
        // The Missions tab of the shared profile page opens directly; its loader loads the briefings of the commander
        // as a fragment (ADR-064).
        String tabs = "/user-profile/" + user("it-commander").profileId() + "/tabs/briefings";
        mvc.perform(get(commanderPage("it-commander")).with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"torg-up-tab-briefings\"")))
                .andExpect(content().string(containsString("hx-get=\"" + tabs + "\"")));
        mvc.perform(get(tabs).with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-get=\"" + commanderBriefings("it-commander") + "\"")));
        mvc.perform(get(commanderBriefings("it-commander")).with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(briefing)))
                .andExpect(content().string(not(containsString("<html"))));
        mvc.perform(get("/user-profile/me").with(login("it-commander", "COMMANDER")))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/user-profile/" + user("it-commander").profileId()));
        // Another user sees neither the tabs nor the briefings; the fragment answers like an unknown profile.
        mvc.perform(get(commanderPage("it-commander")).with(login("test-player-a", "PLAYER")))
                .andExpect(content().string(not(containsString("dcis-tab-briefings"))));
        mvc.perform(get(commanderBriefings("it-commander")).with(login("test-player-a", "PLAYER")))
                .andExpect(Notices.notFound());

        mvc.perform(post(briefing + "/delete").with(login("it-commander", "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(post(briefing + "/restore").with(login("it-commander", "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(post(briefing + "/delete").with(login("it-orga", "ORGA")).with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(get("/briefings").with(login("it-orga", "ORGA")).queryParam("includeDeleted", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(briefing + "/restore")));
    }

    @Test
    void aHandlerNeitherReadsNorRegistersForABriefingOfAnUnpublishedMission() throws Exception {
        MvcResult mission = mvc.perform(post("/missions/new").with(login("it-orga", "ORGA")).with(csrf())
                        .param("name", "Invented Draft").param("description", "Made up.")
                        .param("start", "2027-03-15").param("period", "P1M")
                        .param("successCriteria", "One").param("goodSuccessCriteria", "Two")
                        .param("outstandingSuccessCriteria", "Three").param("factions", "delphi-council"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String missionId = idOf(mission);
        try {
            String own = operative("delphi-council", "it-player-c", "Ica Solo").getId().toString();
            MvcResult created = mvc.perform(post("/briefings/new").with(login("it-commander", "COMMANDER")).with(csrf())
                            .param("mission", missionId).param("faction", "delphi-council")
                            .param("date", "2027-03-20").param("hour", "19").param("minute", "00").param("timeZone", "UTC").param("location", "Invented table 7")
                            .param("maxOperatives", "5").param("reservedPlaces", "0"))
                    .andReturn();
            if (created.getResponse().getStatus() != 303) {
                // the commander may not read an unpublished mission; an orga creates the briefing instead
                created = mvc.perform(post("/briefings/new").with(login("it-orga", "ORGA")).with(csrf())
                                .param("mission", missionId).param("faction", "delphi-council")
                                .param("date", "2027-03-20").param("hour", "19").param("minute", "00").param("timeZone", "UTC").param("location", "Invented table 7")
                            .param("maxOperatives", "5").param("reservedPlaces", "0"))
                        .andExpect(status().isSeeOther())
                        .andReturn();
            }
            String briefing = "/briefings/" + idOf(created);

            // a handler neither reads nor registers for a briefing of an unpublished mission
            mvc.perform(get(briefing).with(login("it-player-c", "PLAYER"))).andExpect(Notices.notFound());
            mvc.perform(post(briefing + "/register").with(login("it-player-c", "PLAYER")).with(csrf())
                            .param("operative", own))
                    .andExpect(Notices.notFound());
            mvc.perform(get(briefing).with(login("it-orga", "ORGA"))).andExpect(status().isOk());
        } finally {
            missions.delete(null, java.util.UUID.fromString(missionId), ORGA);
        }
    }

    @Test
    void aJudgeChangesAndAssignsMissionsButCreatesNone() throws Exception {
        mvc.perform(get("/missions/new").with(login("it-judge", "JUDGE"))).andExpect(status().isForbidden());
        mvc.perform(get("/missions").with(login("it-judge", "JUDGE")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/missions/new"))));
        MvcResult created = mvc.perform(post("/missions/new").with(login("it-orga", "ORGA")).with(csrf())
                        .param("name", "Invented Judged").param("description", "Made up.")
                        .param("start", "2027-04-15").param("period", "P1M")
                        .param("successCriteria", "One").param("goodSuccessCriteria", "Two")
                        .param("outstandingSuccessCriteria", "Three").param("factions", "delphi-council"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String id = idOf(created);
        try {
            mvc.perform(get("/missions/" + id).with(login("it-judge", "JUDGE")))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("/missions/" + id + "/edit")))
                    .andExpect(content().string(containsString("/missions/" + id + "/assign-factions")));
            mvc.perform(post("/missions/" + id + "/assign-factions").with(login("it-judge", "JUDGE")).with(csrf())
                            .param("factions", "other-faction"))
                    .andExpect(status().isSeeOther());
            // a mission needs at least one faction
            mvc.perform(post("/missions/new").with(login("it-orga", "ORGA")).with(csrf())
                            .param("name", "Invented Lonely").param("description", "Made up.")
                            .param("start", "2027-04-15").param("period", "P1M")
                            .param("successCriteria", "One").param("goodSuccessCriteria", "Two")
                            .param("outstandingSuccessCriteria", "Three"))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(content().string(containsString("alert-danger")));
        } finally {
            missions.delete(null, java.util.UUID.fromString(id), ORGA);
        }
    }

    @Test
    void aCommanderRestoresTheOwnDeletedBriefingFromTheList() throws Exception {
        MvcResult created = mvc.perform(post("/briefings/new").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("mission", MISSION_ID).param("faction", "delphi-council")
                        .param("date", "2026-03-01").param("hour", "19").param("minute", "00").param("timeZone", "UTC").param("location", "Invented table 3")
                        .param("maxOperatives", "5").param("reservedPlaces", "0"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String briefing = "/briefings/" + idOf(created);
        // the commander does not read the deleted briefing, so the delete leads to the list, not to its details
        mvc.perform(post(briefing + "/delete").with(login("it-commander", "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/briefings"));

        // the details of a deleted briefing stay with the managers, the list offers the restore action
        mvc.perform(get(briefing).with(login("it-commander", "COMMANDER"))).andExpect(Notices.notFound());
        mvc.perform(get("/briefings").with(login("it-commander", "COMMANDER")).queryParam("includeDeleted", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(briefing + "/restore")));
        mvc.perform(get(commanderBriefings("it-commander")).with(login("it-commander", "COMMANDER"))
                        .queryParam("includeDeleted", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(briefing + "/restore")));
        mvc.perform(get("/briefings").with(login("test-player-a", "PLAYER")).queryParam("includeDeleted", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(briefing))));
        mvc.perform(post(briefing + "/restore").with(login("it-commander", "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(get(briefing).with(login("it-commander", "COMMANDER"))).andExpect(status().isOk());
        mvc.perform(post(briefing + "/delete").with(login("it-orga", "ORGA")).with(csrf()))
                .andExpect(status().isSeeOther());
    }

    @Test
    void theCommanderFillsAReservedPlaceAndAHandlerCannotRegisterForAFullBriefing() throws Exception {
        MvcResult created = mvc.perform(post("/briefings/new").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("mission", MISSION_ID).param("faction", "delphi-council")
                        .param("date", "2026-03-02").param("hour", "19").param("minute", "00").param("timeZone", "UTC").param("location", "Invented table 4")
                        .param("maxOperatives", "2").param("reservedPlaces", "1"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String id = idOf(created);
        String briefing = "/briefings/" + id;
        String home = operative("delphi-council", "it-player-a", "Ila Home").getId().toString();
        String second = operative("delphi-council", "it-player-b", "Ilo Second").getId().toString();
        String third = operative("delphi-council", "it-player-b", "Ily Third").getId().toString();

        // The form shows the stored places, and an edit that sends them keeps them.
        mvc.perform(get(briefing + "/edit").with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"maxOperatives\"")))
                .andExpect(content().string(containsString("name=\"reservedPlaces\"")));
        mvc.perform(post(briefing + "/edit").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("version", "0").param("faction", "delphi-council").param("date", "2026-03-02").param("hour", "19").param("minute", "30").param("timeZone", "UTC")
                        .param("location", "Invented table 4").param("maxOperatives", "many")
                        .param("reservedPlaces", "1"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post(briefing + "/edit").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("version", "0").param("faction", "delphi-council").param("date", "2026-03-02").param("hour", "19").param("minute", "30").param("timeZone", "UTC")
                        .param("location", "Invented table 4").param("maxOperatives", "2")
                        .param("reservedPlaces", "1"))
                .andExpect(status().isSeeOther());
        assertThat(stored(id).getMaxOperatives()).isEqualTo(2);
        assertThat(stored(id).getReservedPlaces()).isEqualTo(1);

        // One place is open for handlers and one is reserved for the commander.
        mvc.perform(post(briefing + "/register").with(login("it-player-a", "PLAYER")).with(csrf())
                        .param("operative", home))
                .andExpect(status().isSeeOther());
        mvc.perform(post(briefing + "/confirm").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("operative", home))
                .andExpect(status().isSeeOther());
        assertThat(stored(id).openPlaces()).isZero();

        // The briefing is full: a handler is rejected, the commander sees the hint and the reserved place.
        mvc.perform(post(briefing + "/register").with(login("it-player-b", "PLAYER")).with(csrf())
                        .param("operative", second))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("alert-danger")));
        mvc.perform(get(briefing).with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"briefing-full\"")))
                .andExpect(content().string(containsString("id=\"add-operative\"")))
                .andExpect(content().string(containsString(briefing + "/add")));
        mvc.perform(get(briefing).with(login("it-player-b", "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("id=\"add-operative\""))))
                .andExpect(content().string(not(containsString("id=\"register-operative\""))));
        mvc.perform(post(briefing + "/add").with(login("it-player-b", "PLAYER")).with(csrf())
                        .param("operative", second))
                .andExpect(status().is4xxClientError());

        // The commander adds an operative personally; that uses the reserved place at once. The addition is the consent
        // of the commander, so the registration waits until the handler of the operative confirms it.
        mvc.perform(post(briefing + "/add").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("operative", second))
                .andExpect(status().isSeeOther());
        assertThat(stored(id).getReservedPlaces()).isZero();
        assertThat(stored(id).confirmedCount()).isEqualTo(1);
        mvc.perform(post(briefing + "/confirm").with(login("it-player-b", "PLAYER")).with(csrf())
                        .param("operative", second))
                .andExpect(status().isSeeOther());
        assertThat(stored(id).confirmedCount()).isEqualTo(2);
        // Now no place is left, not even a reserved one.
        mvc.perform(post(briefing + "/add").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("operative", third))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("alert-danger")));
        mvc.perform(get("/briefings").with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Open places")));
        mvc.perform(post(briefing + "/delete").with(login("it-orga", "ORGA")).with(csrf()))
                .andExpect(status().isSeeOther());
    }

    @Test
    void theCommanderAddsAnOperativeOfAnotherFactionOnlyWithTheAcknowledgement() throws Exception {
        MvcResult created = mvc.perform(post("/briefings/new").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("mission", MISSION_ID).param("faction", "delphi-council")
                        .param("date", "2026-03-03").param("hour", "19").param("minute", "00").param("timeZone", "UTC").param("location", "Invented table 5")
                        .param("maxOperatives", "3").param("reservedPlaces", "1"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String briefing = "/briefings/" + idOf(created);
        operative("delphi-council", "it-player-a", "Ina Picker");
        String guest = operative("other-faction", "it-player-b", "Iko Guest").getId().toString();

        // The picker offers the operatives of other factions in a group per faction, with the acknowledgement.
        mvc.perform(get(briefing).with(login("it-commander", "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<optgroup label=")))
                .andExpect(content().string(containsString("value=\"" + guest + "\"")))
                .andExpect(content().string(containsString("id=\"add-acknowledged\"")));
        mvc.perform(post(briefing + "/add").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("operative", guest))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("must approve explicitly")));
        mvc.perform(post(briefing + "/add").with(login("it-commander", "COMMANDER")).with(csrf())
                        .param("operative", guest).param("acknowledged", "true"))
                .andExpect(status().isSeeOther());
        // The addition is the consent of the commander; the handler of the guest still confirms.
        assertThat(stored(idOf(created)).confirmedCount()).isZero();
        mvc.perform(post(briefing + "/confirm").with(login("it-player-b", "PLAYER")).with(csrf())
                        .param("operative", guest).param("acknowledged", "true"))
                .andExpect(status().isSeeOther());
        assertThat(stored(idOf(created)).confirmedCount()).isEqualTo(1);
        mvc.perform(post(briefing + "/delete").with(login("it-orga", "ORGA")).with(csrf()))
                .andExpect(status().isSeeOther());
    }

    private Briefing stored(final String id) {
        return briefingQuery.findByIdForRequest(UUID.fromString(id), null, true, ORGA).orElseThrow();
    }
}
