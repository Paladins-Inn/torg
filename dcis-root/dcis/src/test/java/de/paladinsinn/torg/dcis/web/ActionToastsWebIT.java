/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.message.UserToasts;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestUserProfiles.TestUser;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The toasts about the result of an action with the real use cases, transactions, and events (ADR-024): the life cycle
 * of a mission, an entry of the history added with HTMX, the shared profile pages, and a refused action.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class ActionToastsWebIT {
    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private UserProfileQuery profiles;
    @Autowired
    private UserProfileCommand profileCommand;

    private MockMvc mvc;
    private TestUser user;
    private String mission;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        user = new TestUserProfiles.Users(profileLogin).withRoles("action-toasts", "ORGA");
    }

    @AfterEach
    void removeTestData() {
        if (mission != null) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", UUID.fromString(mission));
            jdbc.update("DELETE FROM dcis_mission_faction WHERE mission_id = ?", UUID.fromString(mission));
            jdbc.update("DELETE FROM dcis_mission WHERE id = ?", UUID.fromString(mission));
        }
    }

    private RequestPostProcessor orga() {
        return user.login("ORGA");
    }

    private MockHttpServletRequestBuilder form(final String path, final String name) {
        return post(path).with(orga()).with(csrf()).param("name", name).param("start", "2027-01-15")
                .param("periodMonths", "2").param("factions", "delphi-council").param("description", "Made up.")
                .param("successCriteria", "One").param("goodSuccessCriteria", "Two")
                .param("outstandingSuccessCriteria", "Three");
    }

    private void create() throws Exception {
        MvcResult created = mvc.perform(form("/missions/new", "SYN Toast mission"))
                .andExpect(Toasts.redirect(startsWith("/missions/"), "mission-saved")).andReturn();
        mission = created.getResponse().getRedirectedUrl().substring("/missions/".length());
    }

    @Test
    void theLifeCycleOfAMissionShowsOneToastForEachAction() throws Exception {
        create();
        String page = "/missions/" + mission;
        MvcResult edited = mvc.perform(form(page + "/edit", "SYN Toast mission II").param("shownPublished", "false"))
                .andExpect(Toasts.redirect(page, "mission-saved")).andReturn();

        // The page shows it once, visible without JavaScript; a reload shows nothing.
        MockHttpSession session = (MockHttpSession) edited.getRequest().getSession(false);
        mvc.perform(get("/missions").session(session)).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-torg-toast-code=\"mission-saved\""))));
        mvc.perform(get(page).session(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString("toast show torg-toast torg-toast-success")))
                .andExpect(content().string(containsString("The mission is saved.")));
        mvc.perform(get(page).session(session))
                .andExpect(content().string(not(containsString("The mission is saved."))));

        mvc.perform(post(page + "/delete").with(orga()).with(csrf()))
                .andExpect(Toasts.redirect(page, "mission-deleted"));
        mvc.perform(post(page + "/restore").with(orga()).with(csrf()))
                .andExpect(Toasts.redirect(page, "mission-restored"));
    }

    @Test
    void anEntryOfTheHistoryShowsItsToastInTheAnswerToHtmx() throws Exception {
        create();
        String history = "/missions/" + mission + "/history";

        mvc.perform(post(history).with(orga()).with(csrf()).header("HX-Request", "true")
                        .param("type", "private").param("data", "SYN entry"))
                .andExpect(status().isOk())
                .andExpect(header().string(UserToasts.HX_TRIGGER, containsString("\"code\":\"history-entry-added\"")))
                .andExpect(content().string(not(containsString("The entry is added to the history."))));
        mvc.perform(post(history).with(orga()).with(csrf()).param("type", "private").param("data", "SYN entry II"))
                .andExpect(status().isOk()).andExpect(header().doesNotExist(UserToasts.HX_TRIGGER));
        mvc.perform(post(history).with(orga()).with(csrf()).header("HX-Request", "true").param("type", "private"))
                .andExpect(status().isOk()).andExpect(header().doesNotExist(UserToasts.HX_TRIGGER));
    }

    @Test
    void theSharedProfilePagesShowTheirToastInTheLayoutOfTheDcis() throws Exception {
        TestUserProfiles.publish(profiles, profileCommand, user);
        String page = "/user-profile/" + user.profileId();
        MvcResult saved = mvc.perform(post(page + "/edit").with(orga()).with(csrf())
                        .param("version", String.valueOf(jdbc.queryForObject(
                                "SELECT version FROM torg_user_profile WHERE id = ?", Long.class, user.profileId())))
                        .param("name", "SYN Toast " + UUID.randomUUID()).param("timeZone", "UTC"))
                .andExpect(Toasts.redirect(page, "user-profile.profile-saved")).andReturn();

        mvc.perform(get(page).session((MockHttpSession) saved.getRequest().getSession(false)))
                .andExpect(content().string(containsString("The profile is saved.")));
    }

    @Test
    void aRefusedActionShowsNoResult() throws Exception {
        MvcResult refused = mvc.perform(form("/missions/new", ""))
                .andExpect(status().isUnprocessableContent()).andReturn();

        assertThat(refused.getResponse().getContentAsString()).doesNotContain("torg-toast-success");
    }
}
