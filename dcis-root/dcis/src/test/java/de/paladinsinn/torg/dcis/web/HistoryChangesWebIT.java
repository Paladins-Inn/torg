/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The changed values of a history entry from the form over the change log to the fragment and the REST API (ADR-053,
 * ADR-066): each role gets another answer for the same entry.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class HistoryChangesWebIT {
    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private TestUserProfiles.Users users;
    private String owner;
    private String other;
    private String orga;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
        String run = UUID.randomUUID().toString().substring(0, 8);
        owner = "owner" + run;
        other = "other" + run;
        orga = "orga" + run;
    }

    private RequestPostProcessor login(final String name, final String... roles) {
        return users.get(name).login(roles);
    }

    private String text(final String url, final RequestPostProcessor user, final int status) throws Exception {
        var response = mvc.perform(get(url).with(user)).andReturn().getResponse();
        assertThat(response.getStatus()).as(url).isEqualTo(status);
        return response.getContentAsString();
    }

    private String register(final String name) throws Exception {
        String url = mvc.perform(post("/operative/new").with(login(owner, "HANDLER")).with(csrf())
                        .param("faction", "delphi-council").param("name", name)
                        .param("cosm", "core-earth").param("occupation", "SYN first occupation"))
                .andReturn().getResponse().getRedirectedUrl();
        return url.substring(0, url.indexOf('?') < 0 ? url.length() : url.indexOf('?'));
    }

    /** The newest entry of an operative with a revision. */
    private String newestEntry(final String operative) {
        return jdbc.queryForObject("SELECT id::text FROM history_entry WHERE owner_id = ?::uuid AND revision IS NOT NULL"
                + " ORDER BY created DESC, revision DESC LIMIT 1", String.class,
                operative.substring(operative.lastIndexOf('/') + 1));
    }

    @Test
    void eachRoleSeesItsPartOfAChangeOfAnOperative() throws Exception {
        String name = "Syn-" + UUID.randomUUID().toString().substring(0, 8);
        String operative = register(name);
        String creation = newestEntry(operative);
        assertThat(mvc.perform(post(operative + "/edit").with(login(orga, "ORGA")).with(csrf())
                .param("name", name + "-two").param("occupation", "SYN second occupation").param("xp", "60")
                .param("notes", "SYN internal remark")).andReturn().getResponse().getStatus()).isEqualTo(303);
        String entry = newestEntry(operative);
        String changes = operative + "/history/" + entry + "/changes";

        assertThat(text(operative + "/history", anonymous(), 200)).contains("hx-get=\"" + changes + "\"",
                "<details class=\"torg-history-changes\"");
        String visitor = text(changes, anonymous(), 200);
        assertThat(visitor).contains("SYN first occupation", "SYN second occupation", name + "-two", "Occupation", "60")
                .doesNotContain("SYN internal remark", "Internal notes", "<html");
        assertThat(text(changes, login(owner, "HANDLER"), 200)).doesNotContain("SYN internal remark");
        assertThat(text(changes, login(orga, "ORGA"), 200)).contains("SYN internal remark", "Internal notes")
                .isNotEqualTo(visitor);
        assertThat(text(changes, anonymous(), 200)).contains("Before", "After");

        String created = operative + "/history/" + creation + "/changes";
        assertThat(text(created, login(owner, "HANDLER"), 200)).contains("SYN first occupation", "Owner", "empty");
        assertThat(text(created, login(other, "HANDLER"), 200)).contains("SYN first occupation")
                .doesNotContain("Owner");

        String api = "/api" + changes;
        String json = text(api, anonymous(), 200);
        assertThat(JsonPath.<List<String>>read(json, "$.changes[*].field")).contains("name", "occupation", "xp")
                .doesNotContain("notes", "owner");
        assertThat(JsonPath.<Boolean>read(json, "$.created")).isFalse();
        assertThat(JsonPath.<List<Boolean>>read(text("/api" + operative + "/history", anonymous(), 200),
                "$.content[*].hasChanges")).contains(true);
        text("/api" + operative + "/history/" + UUID.randomUUID() + "/changes", anonymous(), 404);
        text("/api/operative/" + UUID.randomUUID() + "/history/" + entry + "/changes", anonymous(), 404);
    }

    @Test
    void aProfileComparesItsOwnFieldsAndTheDataOfTheDcis() throws Exception {
        UUID profile = users.get(owner).profileId();
        UUID blocked = users.get(other).profileId();
        String page = "/user-profile/" + profile;
        assertThat(mvc.perform(post(page + "/edit").with(login(owner, "HANDLER")).with(csrf())
                .param("name", "SYN renamed user").param("timeZone", "Europe/Berlin").param("publiclyVisible", "true"))
                .andReturn().getResponse().getStatus()).isEqualTo(303);
        String entry = jdbc.queryForObject("SELECT id::text FROM torg_user_profile_history WHERE user_profile_id = ?"
                + " AND type = 'MODIFIED' AND revision IS NOT NULL", String.class, profile);
        String changes = page + "/history/" + entry + "/changes";

        assertThat(text(page + "/history", anonymous(), 200)).contains("hx-get=\"" + changes + "\"");
        assertThat(text(changes, anonymous(), 200)).contains("SYN renamed user").doesNotContain("Europe/Berlin");
        assertThat(text(changes, login(owner, "HANDLER"), 200)).contains("SYN renamed user", "Europe/Berlin", "Time zone");
        assertThat(text("/api" + changes, anonymous(), 200)).contains("SYN renamed user")
                .doesNotContain("Europe/Berlin", blocked.toString());
    }
}
