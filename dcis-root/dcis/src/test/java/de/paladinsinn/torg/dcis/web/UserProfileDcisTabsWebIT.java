/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestUserProfiles.TestUser;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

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
 * The shared profile pages of torg-security in the DCIS (ADR-056, ADR-064): the DCIS layout around them, the menu entry
 * of the admins, the tabs of the DCIS with their access rules, the forms of the blacklist and of the commander
 * factions, and the redirect of a former tab name. All users are synthetic.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class UserProfileDcisTabsWebIT {
    private static final String FACTION = "delphi-council";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private UserProfileQuery profiles;
    @Autowired
    private UserProfileCommand profileCommand;

    private MockMvc mvc;
    private TestUserProfiles.Users users;
    private String run;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    private static String profile(final TestUser user) {
        return "/user-profile/" + user.profileId();
    }

    @Test
    void theSharedPagesRenderInTheDcisLayoutAndTheAdminMenuListsTheProfiles() throws Exception {
        TestUser admin = users.withRoles("tabs-admin-" + run, "ADMIN");
        TestUser handler = users.withRoles("tabs-handler-" + run, "HANDLER");

        mvc.perform(get("/user-profile"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-main\"")))
                .andExpect(content().string(containsString("class=\"torg-user-profile\"")))
                .andExpect(content().string(containsString("id=\"dcisSidebar\"")));
        mvc.perform(get(profile(admin)).with(admin.login("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-admin-user-profiles\"")))
                .andExpect(content().string(containsString(
                        "href=\"/user-profile?includeLocked=true&amp;includeClosed=true\"")));
        mvc.perform(get(profile(handler)).with(handler.login("HANDLER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-main\"")))
                .andExpect(content().string(not(containsString("id=\"dcis-admin-user-profiles\""))));
    }

    @Test
    void theOwnerSeesTheTabsOfTheDcisAndAnonymousVisitorsOnlyTheOperatives() throws Exception {
        TestUser handler = users.withRoles("tabs-public-" + run, "HANDLER");
        TestUserProfiles.publish(profiles, profileCommand, handler);
        String page = profile(handler);

        mvc.perform(get(page).with(handler.login("HANDLER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"torg-up-tab-operatives\"")))
                .andExpect(content().string(containsString("id=\"torg-up-tab-blacklist\"")))
                // The tabs of a commander show only on a profile with the role commander.
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-briefings\""))))
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-reports\""))))
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-commander-factions\""))));
        TestUser commander = users.withRoles("tabs-public-commander-" + run, "COMMANDER");
        mvc.perform(get(profile(commander)).with(commander.login("COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"torg-up-tab-operatives\"")))
                .andExpect(content().string(containsString("id=\"torg-up-tab-briefings\"")))
                .andExpect(content().string(containsString("id=\"torg-up-tab-reports\"")))
                .andExpect(content().string(containsString("id=\"torg-up-tab-blacklist\"")))
                .andExpect(content().string(containsString("id=\"torg-up-tab-commander-factions\"")));
        mvc.perform(get(page))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"torg-up-tab-operatives\"")))
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-blacklist\""))))
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-briefings\""))));
        mvc.perform(get(page + "/tabs/operatives"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-get=\"" + page + "/operatives\"")));
        mvc.perform(get(page + "/operatives"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-handler-operatives\"")));
        mvc.perform(get(page + "/tabs/blacklist"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get(page + "/blacklist"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void theOrgaSeesTheMissionsAndReportsOfACommanderButNotOfOtherProfiles() throws Exception {
        TestUser commander = users.withRoles("tabs-orga-commander-" + run, "COMMANDER");
        TestUser handler = users.withRoles("tabs-orga-handler-" + run, "HANDLER");
        TestUser orga = users.withRoles("tabs-orga-" + run, "ORGA");
        TestUser other = users.withRoles("tabs-orga-other-" + run, "HANDLER");
        TestUserProfiles.publish(profiles, profileCommand, commander);
        TestUserProfiles.publish(profiles, profileCommand, handler);
        String page = profile(commander);

        mvc.perform(get(page).with(orga.login("ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"torg-up-tab-briefings\"")))
                .andExpect(content().string(containsString("id=\"torg-up-tab-reports\"")))
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-blacklist\""))))
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-commander-factions\""))));
        mvc.perform(get(page + "/tabs/briefings").with(orga.login("ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-get=\"" + page + "/briefings\"")));
        mvc.perform(get(page + "/tabs/reports").with(orga.login("ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hx-get=\"" + page + "/reports\"")));
        mvc.perform(get(page).with(other.login("HANDLER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-briefings\""))))
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-reports\""))));
        mvc.perform(get(page + "/tabs/reports").with(other.login("HANDLER")))
                .andExpect(status().isNotFound());
        mvc.perform(get(profile(handler)).with(orga.login("ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-briefings\""))))
                .andExpect(content().string(not(containsString("id=\"torg-up-tab-reports\""))));
        mvc.perform(get(profile(handler) + "/tabs/briefings").with(orga.login("ORGA")))
                .andExpect(status().isNotFound());
    }

    @Test
    void theFormerNameOfTheMissionsTabLeadsToTheSharedTab() throws Exception {
        TestUser commander = users.withRoles("tabs-former-" + run, "COMMANDER");

        mvc.perform(get(profile(commander)).queryParam("tab", "commander").with(commander.login("COMMANDER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(profile(commander) + "?tab=briefings"));
    }

    @Test
    void theOwnerChangesTheBlacklistInItsFormAndAJudgeReadsIt() throws Exception {
        TestUser owner = users.withRoles("tabs-owner-" + run, "HANDLER");
        TestUser blocked = users.withRoles("tabs-blocked-" + run, "HANDLER");
        TestUser judge = users.withRoles("tabs-judge-" + run, "JUDGE");
        TestUser other = users.withRoles("tabs-other-" + run, "HANDLER");
        TestUserProfiles.publish(profiles, profileCommand, owner);
        TestUserProfiles.publish(profiles, profileCommand, blocked);
        String page = profile(owner);

        mvc.perform(get(page + "/blacklist").with(owner.login("HANDLER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nobody is on the blacklist.")))
                .andExpect(content().string(containsString("href=\"" + page + "/blacklist/edit\"")));
        mvc.perform(get(page + "/blacklist/edit").with(owner.login("HANDLER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-main\"")))
                .andExpect(content().string(containsString("value=\"" + blocked.profileId() + "\"")));
        mvc.perform(post(page + "/blacklist/edit").with(owner.login("HANDLER")).with(csrf())
                        .param("blacklist", blocked.profileId().toString()))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(page + "?tab=blacklist"));
        mvc.perform(get(page + "/blacklist").with(judge.login("JUDGE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(blocked.userName())));
        mvc.perform(get(page + "/blacklist").with(other.login("HANDLER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void theOwnerOfACommanderProfileChoosesTheFactionsInTheirForm() throws Exception {
        TestUser commander = users.withRoles("tabs-commander-" + run, "COMMANDER");
        TestUser judge = users.withRoles("tabs-cf-judge-" + run, "JUDGE");
        String page = profile(commander);

        mvc.perform(get(page + "/commander-factions").with(commander.login("COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + page + "/commander-factions/edit\"")));
        mvc.perform(get(page + "/commander-factions/edit").with(commander.login("COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-commander-faction-" + FACTION + "\"")));
        mvc.perform(post(page + "/commander-factions/edit").with(commander.login("COMMANDER")).with(csrf())
                        .param("factions", FACTION))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(page + "?tab=commander-factions"));
        mvc.perform(get(page + "/commander-factions").with(judge.login("JUDGE")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/commander-factions/edit"))))
                .andExpect(content().string(not(containsString("No factions chosen."))));
        mvc.perform(get(page + "/commander-factions/edit").with(judge.login("JUDGE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void refusedProfileFormsNameTheirErrorsAtTheFields() throws Exception {
        TestUser owner = users.withRoles("tabs-refused-" + run, "HANDLER");
        String page = profile(owner);

        String blacklist = mvc.perform(post(page + "/blacklist/edit").with(owner.login("HANDLER")).with(csrf())
                        .param("blacklist", owner.profileId().toString()))
                .andExpect(status().isUnprocessableContent()).andReturn().getResponse().getContentAsString();
        assertThat(RefusedForms.fields(blacklist)).containsExactly("dcis-blacklist");

        String factions = mvc.perform(post(page + "/commander-factions/edit").with(owner.login("HANDLER")).with(csrf())
                        .param("factions", FACTION))
                .andExpect(status().isUnprocessableContent()).andReturn().getResponse().getContentAsString();
        assertThat(RefusedForms.fields(factions)).containsExactly("dcis-commander-factions");
    }
}
