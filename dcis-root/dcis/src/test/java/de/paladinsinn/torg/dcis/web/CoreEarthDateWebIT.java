/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.api.events.cloud.BriefingUpdatedV1;
import de.paladinsinn.torg.dcis.api.events.cloud.CampaignUpdatedV1;
import de.paladinsinn.torg.dcis.api.events.cloud.DebriefUpdatedV1;
import de.paladinsinn.torg.dcis.api.events.cloud.MissionUpdatedV1;
import de.paladinsinn.torg.dcis.api.events.cloud.NoteToOperativesUpdatedV1;
import de.paladinsinn.torg.dcis.api.events.cloud.ReportUpdatedV1;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The Core Earth Date (CED) of the data objects in the pages (ADR-062): first on the tiles and detail pages with the real
 * date below it, preset in the forms, and the repetition of all objects by an admin.
 */
@SpringBootTest
@RecordApplicationEvents
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class CoreEarthDateWebIT {
    private static final String MISSION = "30000000-0000-4000-8000-000000000001";
    private static final String BRIEFING = "40000000-0000-4000-8000-000000000001";
    private static final String DEBRIEF = "50000000-0000-4000-8000-000000000001";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ApplicationEvents events;

    private MockMvc mvc;
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
    }

    private RequestPostProcessor login(final String... roles) {
        return users.get("ced-user").login(roles);
    }

    private String page(final String path) throws Exception {
        return mvc.perform(get(path).with(login("ORGA", "ADMIN", "COMMANDER"))).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"/missions,Start:", "/briefings,Play date:", "/debriefs,Play date:", "/reports,Real date:",
            "/notes-to-operatives,Published"})
    void theTilesShowTheCedBeforeTheRealDate(final String path, final String realDate) throws Exception {
        String html = page(path);

        assertThat(html).contains("<abbr title=\"Core Earth Date (CED)\">CED</abbr>");
        assertThat(html.indexOf(realDate, html.indexOf("dcis-ced"))).isPositive();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"/missions/" + MISSION, "/briefings/" + BRIEFING, "/debriefs/" + DEBRIEF})
    void theDetailPagesShowTheCedFirst(final String path) throws Exception {
        String html = page(path);

        assertThat(html.substring(html.indexOf("<dl class=\"row dcis-facts\">")).replaceAll("\\s+", " "))
                .startsWith("<dl class=\"row dcis-facts\"> <dt class=\"col-sm-3\">Core Earth Date (CED)</dt>");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"/missions/new,2017-04-02", "/briefings/new,2017-04-02", "/reports/new,2017-04-02",
            "/notes-to-operatives/new,2017-04-02", "/history/new,2017-04-02", "/missions/" + MISSION + "/edit,2018-03-01",
            "/debriefs/" + DEBRIEF + "/edit,2018-03-10"})
    void theFormsPresetTheCed(final String path, final String day) throws Exception {
        assertThat(page(path).replaceAll("\\s+", " "))
                .contains("id=\"f-ced\" name=\"ced\" type=\"date\" value=\"" + day + "\"");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"/missions/new", "/briefings/new", "/reports/new", "/notes-to-operatives/new", "/history/new",
            "/debriefs/" + DEBRIEF + "/edit"})
    void aValueThatIsNoDayIsRefusedAtTheField(final String path) throws Exception {
        String html = mvc.perform(post(path).with(login("ORGA", "ADMIN", "COMMANDER")).with(csrf())
                        .param("ced", "no day").param("shownFor", "delphi-council"))
                .andExpect(status().isUnprocessableContent()).andReturn().getResponse().getContentAsString();

        assertThat(RefusedForms.fields(html)).contains("f-ced");
        assertThat(html).contains("value=\"no day\"");
    }

    @Test
    void aMissionKeepsItsCedAndTheHistoryShowsItsChange() throws Exception {
        String location = mvc.perform(mission("/missions/new").param("ced", "2018-04-01"))
                .andExpect(status().isSeeOther()).andReturn().getResponse().getHeader("Location");
        UUID id = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        try {
            mvc.perform(mission(location + "/edit").param("shownPublished", "false")).andExpect(status().isSeeOther());
            assertThat(ced(id)).as("a form without a CED keeps it").isEqualTo("2018-04-01");
            mvc.perform(mission(location + "/edit").param("shownPublished", "false").param("ced", "2018-04-02")
                    .param("historyEntry", "SYN new day")).andExpect(status().isSeeOther());
            assertThat(ced(id)).isEqualTo("2018-04-02");

            UUID entry = jdbc.queryForObject("SELECT id FROM history_entry WHERE owner_id = ? AND data = 'SYN new day'",
                    UUID.class, id);
            mvc.perform(get(location + "/history/" + entry + "/changes").with(login("ORGA"))).andExpect(status().isOk())
                    .andExpect(content().string(containsString("Core Earth Date (CED)")))
                    .andExpect(content().string(containsString("2018")));
        } finally {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", id);
            jdbc.update("DELETE FROM dcis_mission_faction WHERE mission_id = ?", id);
            jdbc.update("DELETE FROM dcis_mission WHERE id = ?", id);
        }
    }

    private String ced(final UUID mission) {
        return jdbc.queryForObject("SELECT ced::text FROM dcis_mission WHERE id = ?", String.class, mission);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder mission(final String path) {
        return post(path).with(login("ORGA")).with(csrf()).param("name", "SYN CED Mission")
                .param("description", "Made up.").param("start", "2027-01-15").param("period", "P2M")
                .param("successCriteria", "One").param("goodSuccessCriteria", "Two")
                .param("outstandingSuccessCriteria", "Three").param("factions", "delphi-council");
    }

    @Test
    void anAdminSendsAllObjectsAgainWithoutHistory() throws Exception {
        Integer entries = jdbc.queryForObject("SELECT count(*) FROM history_entry", Integer.class);
        mvc.perform(get("/campaign").with(login("ADMIN"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/campaign/repetition\"")));

        mvc.perform(post("/campaign/repetition").with(login("ADMIN")).with(csrf()))
                .andExpect(Toasts.redirect("/campaign", "campaign-repeated"));

        assertThat(events.stream(CampaignUpdatedV1.class)).hasSize(1);
        assertThat(events.stream(MissionUpdatedV1.class)).anySatisfy(event -> {
            assertThat(event.data().id()).hasToString(MISSION);
            assertThat(event.data().ced()).isEqualTo("2018-03-01");
        });
        assertThat(events.stream(BriefingUpdatedV1.class)).anySatisfy(event ->
                assertThat(event.data().ced()).isEqualTo("2018-03-10"));
        assertThat(events.stream(DebriefUpdatedV1.class)).anySatisfy(event ->
                assertThat(event.data().ced()).isEqualTo("2018-03-10"));
        assertThat(events.stream(NoteToOperativesUpdatedV1.class)).anySatisfy(event ->
                assertThat(event.data().ced()).isEqualTo("2018-03-15"));
        assertThat(events.stream(ReportUpdatedV1.class)).anySatisfy(event ->
                assertThat(event.data().ced()).isEqualTo("2018-03-20"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry", Integer.class)).isEqualTo(entries);
    }

    @Test
    void orgaCannotSendTheObjectsAgain() throws Exception {
        mvc.perform(get("/campaign").with(login("ORGA"))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/campaign/repetition"))));

        mvc.perform(post("/campaign/repetition").with(login("ORGA")).with(csrf())).andExpect(status().isForbidden());

        assertThat(events.stream(MissionUpdatedV1.class)).isEmpty();
    }

    @Test
    void theCedOfADebriefChangesOnItsOwn() throws Exception {
        Map<String, Object> stored = jdbc.queryForMap("SELECT * FROM dcis_debrief WHERE id = ?::uuid", DEBRIEF);
        Map<String, Object> member = jdbc.queryForMap("SELECT * FROM dcis_operative_debrief WHERE debrief_id = ?::uuid",
                DEBRIEF);
        String operative = member.get("operative_id").toString();
        try {
            mvc.perform(post("/debriefs/" + DEBRIEF + "/edit").with(login("ORGA", "ADMIN")).with(csrf())
                    .param("ced", "2018-03-12").param("success", stored.get("success").toString().toLowerCase(Locale.ROOT))
                    .param("description", stored.get("description").toString())
                    .param("success." + operative, member.get("success").toString().toLowerCase(Locale.ROOT))
                    .param("description." + operative, member.get("description").toString()))
                    .andExpect(status().isSeeOther());

            assertThat(jdbc.queryForObject("SELECT ced::text FROM dcis_debrief WHERE id = ?::uuid", String.class, DEBRIEF))
                    .isEqualTo("2018-03-12");
            assertThat(jdbc.queryForObject("SELECT ced::text FROM dcis_briefing WHERE id = ?::uuid", String.class, BRIEFING))
                    .isEqualTo("2018-03-10");
        } finally {
            jdbc.update("UPDATE dcis_debrief SET ced = DATE '2018-03-10', version = 0 WHERE id = ?::uuid", DEBRIEF);
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?::uuid", DEBRIEF);
        }
    }
}
