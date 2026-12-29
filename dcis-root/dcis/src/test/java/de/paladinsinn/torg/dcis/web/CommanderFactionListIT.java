/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The factions of a commander are as public as the profile (ADR-056): the tab, and the list of the profiles with its filter and
 * its sort key, in the web UI and in the REST API (ADR-064). A hidden profile appears neither in a page nor in a count.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class CommanderFactionListIT {
    private static final String HOME = "delphi-council";
    private static final String OTHER = "other-faction";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> created = new ArrayList<>();
    private MockMvc mvc;
    private TestUserProfiles.Users users;
    private String run;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
        run = "cfl" + UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void removeTheValues() {
        created.forEach(id -> jdbc.update("DELETE FROM dcis_user_profile_commander_faction WHERE user_profile_id = ?", id));
        jdbc.update("UPDATE dcis_faction SET withdrawn = NULL WHERE slug = ?", OTHER);
    }

    private TestUser commander(final String name, final boolean visible, final String... factions) {
        TestUser user = users.withRoles(run + "-" + name, "COMMANDER");
        jdbc.update("UPDATE torg_user_profile SET name = ?, publicly_visible = ? WHERE id = ?", run + " " + name, visible,
                user.profileId());
        for (String faction : factions) {
            jdbc.update("INSERT INTO dcis_user_profile_commander_faction (user_profile_id, faction_slug) VALUES (?, ?)",
                    user.profileId(), faction);
        }
        created.add(user.profileId());
        return user;
    }

    private String html(final MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    /** The names of this test in the order of the page. */
    private List<String> names(final String html) {
        List<String> names = new ArrayList<>();
        Matcher matcher = Pattern.compile(">" + run + " (\\w+)<").matcher(html);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    @Test
    void everybodyFiltersAndSortsThePublicCommandersByTheirFaction() throws Exception {
        commander("bruno", true, OTHER);
        commander("carla", true, HOME, OTHER);
        commander("dora", true);
        commander("anton", true, HOME);
        commander("hidden", false, HOME);
        var list = get("/user-profile").param("text", run);

        assertThat(names(html(list))).containsExactly("anton", "bruno", "carla", "dora");
        String filtered = html(get("/user-profile").param("text", run).param("commanderFaction", HOME));
        assertThat(names(filtered)).containsExactly("anton", "carla");
        assertThat(filtered).doesNotContain(run + " hidden");
        assertThat(names(html(get("/user-profile").param("text", run).param("sort", "commanderFaction"))))
                .as("the first faction, then the name, then those without").containsExactly("anton", "carla", "bruno", "dora");
        assertThat(names(html(get("/user-profile").param("text", run).param("commanderFaction", "nobody")))).isEmpty();

        String body = html(get("/api/user-profile").param("text", run).param("commanderFaction", HOME)
                .param("sort", "commanderFaction").param("size", "1").param("page", "1"));
        assertThat(JsonPath.<List<String>>read(body, "$.content[*].name")).containsExactly(run + " carla");
        assertThat(JsonPath.<Integer>read(body, "$.totalElements")).as("no hidden profile in the count").isEqualTo(2);
        // A judge manages every profile, so it lists the hidden one too.
        assertThat(names(html(get("/user-profile").param("text", run).param("commanderFaction", HOME)
                .with(users.withRoles(run + "-judge", "JUDGE").login("JUDGE"))))).containsExactly("anton", "carla", "hidden");
    }

    @Test
    void aWithdrawnFactionIsOfferedOnlyWhileACommanderHasIt() throws Exception {
        String option = "<option value=\"" + OTHER + "\"";
        assertThat(html(get("/user-profile"))).contains(option);

        jdbc.update("UPDATE dcis_faction SET withdrawn = now() WHERE slug = ?", OTHER);
        jdbc.update("DELETE FROM dcis_user_profile_commander_faction WHERE faction_slug = ?", OTHER);
        assertThat(html(get("/user-profile"))).doesNotContain(option);
        commander("hidden", false, OTHER);
        assertThat(html(get("/user-profile"))).as("the options reveal no hidden commander").doesNotContain(option);
        assertThat(html(get("/user-profile").with(users.withRoles(run + "-judge", "JUDGE").login("JUDGE")))).contains(option);
        commander("shown", true, OTHER);
        assertThat(html(get("/user-profile"))).contains(option);
    }

    @Test
    void aVisitorSeesTheFactionsOfAPublicCommanderAndNothingOfAHiddenOne() throws Exception {
        String shown = "/user-profile/" + commander("shown", true, HOME).profileId();
        String hidden = "/user-profile/" + commander("hidden", false, HOME).profileId();

        assertThat(html(get(shown))).contains("id=\"torg-up-tab-commander-factions\"")
                .doesNotContain("id=\"torg-up-tab-blacklist\"");
        assertThat(html(get(shown + "/tabs/commander-factions"))).contains("hx-get=\"" + shown + "/commander-factions\"");
        assertThat(html(get(shown + "/commander-factions"))).contains("Delphi Council").doesNotContain("/edit");
        for (String path : List.of("", "/tabs/commander-factions", "/commander-factions")) {
            assertThat(mvc.perform(get(hidden + path)).andReturn().getResponse().getContentAsString())
                    .doesNotContain("Delphi Council</li>", "id=\"torg-up-tab-commander-factions\"");
            assertThat(mvc.perform(get(hidden + path)).andReturn().getResponse().getStatus()).isNotEqualTo(200);
        }
        assertThat(mvc.perform(get(shown + "/commander-factions/edit")).andReturn().getResponse().getStatus())
                .isNotEqualTo(200);
    }
}
