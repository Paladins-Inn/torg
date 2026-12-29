/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.api.events.cloud.CampaignUpdatedV1;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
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
 * The page of the campaign (ADR-062): only {@code ORGA} and {@code ADMIN} open and change it, a change writes the history and
 * sends an event, and the roles of a campaign grant nothing (ADR-056). The campaign of the test data is restored after
 * each test.
 */
@SpringBootTest
@RecordApplicationEvents
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class CampaignWebIT {
    private static final String PATH = "/campaign";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CampaignQuery campaigns;
    @Autowired
    private UserProfileLogin profileLogin;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactions;
    @Autowired
    private ApplicationEvents events;
    @Autowired
    private RoleCatalogue roles;

    private MockMvc mvc;
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
    }

    @AfterEach
    void restoreTheCampaign() {
        Campaign campaign = campaigns.current().orElseThrow();
        jdbc.update("UPDATE dcis_campaign SET name = 'Synthetic Campaign', short_description = 'Invented campaign for tests.',"
                + " ced = DATE '2017-04-02' WHERE id = ?", campaign.getId());
        jdbc.update("DELETE FROM dcis_campaign_faction WHERE campaign_id = ?", campaign.getId());
        jdbc.update("INSERT INTO dcis_campaign_faction VALUES (?, 'delphi-council', 'HERO'), (?, 'other-faction', 'VILLAIN')",
                campaign.getId(), campaign.getId());
        jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", campaign.getId());
        // SQL bypasses the change log, so its former values would no longer fit.
        jdbc.update("DELETE FROM dcis_campaign_faction_aud WHERE campaign_id = ?", campaign.getId());
        jdbc.update("DELETE FROM dcis_campaign_aud WHERE id = ?", campaign.getId());
    }

    private RequestPostProcessor login(final String role) {
        return users.get("campaign-" + role.toLowerCase(java.util.Locale.ROOT)).login(role);
    }

    @Test
    void orgaChangesTheCampaignAndItsHistoryShowsIt() throws Exception {
        mvc.perform(get(PATH).with(login("ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"2017-04-02\"")))
                .andExpect(content().string(containsString("value=\"Synthetic Campaign\"")))
                .andExpect(content().string(containsString("id=\"f-hero-factions-delphi-council\"")))
                .andExpect(content().string(containsString("value=\"Modified campaign\"")))
                .andExpect(content().string(containsString("href=\"/campaign\"")));

        mvc.perform(post(PATH).with(login("ORGA")).with(csrf()).param("name", "SYN Renamed")
                        .param("shortDescription", "").param("ced", "2018-03-31").param("heroFactions", "delphi-council",
                                "synthetic-faction").param("villainFactions", "other-faction")
                        .param("historyEntry", "SYN new month"))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(PATH));

        assertThat(campaigns.currentCed()).isEqualTo("2018-03-31");
        assertThat(campaigns.current().orElseThrow()).satisfies(campaign -> {
            assertThat(campaign.getName()).isEqualTo("SYN Renamed");
            assertThat(campaign.getShortDescription()).isNull();
            assertThat(campaign.getHeroFactions()).containsExactly("delphi-council", "synthetic-faction");
            assertThat(campaign.getVillainFactions()).containsExactly("other-faction");
        });
        assertThat(events.stream(CampaignUpdatedV1.class)).singleElement().satisfies(event ->
                assertThat(event.data().ced()).isEqualTo("2018-03-31"));
        mvc.perform(get(PATH + "/history").with(login("ADMIN")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("SYN new month")));
        java.util.UUID entry = jdbc.queryForObject("SELECT id FROM history_entry WHERE data = 'SYN new month'",
                java.util.UUID.class);
        mvc.perform(get(PATH + "/history/" + entry + "/changes").with(login("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Core Earth Date (CED)")))
                .andExpect(content().string(containsString("2018-03-31")))
                .andExpect(content().string(containsString("Heroes")));
        mvc.perform(get(PATH + "/history/" + java.util.UUID.randomUUID() + "/changes").with(login("ADMIN")))
                .andExpect(status().isNotFound());
        mvc.perform(get(PATH + "/history/" + entry + "/changes").with(login("JUDGE"))).andExpect(status().isForbidden());
    }

    @Test
    void invalidInputIsShownAgain() throws Exception {
        mvc.perform(post(PATH).with(login("ORGA")).with(csrf()).param("name", "")
                        .param("ced", "no day").param("heroFactions", "other-faction")
                        .param("villainFactions", "other-faction"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Name is required.")))
                .andExpect(content().string(containsString("id=\"f-ced-error\"")))
                .andExpect(content().string(containsString("stands on both sides")))
                .andExpect(content().string(containsString("value=\"no day\"")));
        mvc.perform(post(PATH).with(login("ORGA")).with(csrf()).param("name", "SYN"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("id=\"f-ced-error\"")));
        assertThat(campaigns.currentCed()).isEqualTo("2017-04-02");
    }

    /** No JPA version reaches a user, so the last save wins, and the history shows both changes (ADR-062). */
    @Test
    void theLastSaveWinsAndTheHistoryShowsBothChanges() throws Exception {
        save("SYN First", "2018-01-01", "SYN first entry");
        // This user opened the page before the first change; a sent version has no effect.
        mvc.perform(post(PATH).with(login("ADMIN")).with(csrf()).param("version", "0").param("name", "SYN Second")
                .param("ced", "2018-02-02").param("historyEntry", "SYN second entry"))
                .andExpect(status().isSeeOther());

        assertThat(campaigns.current().orElseThrow().getName()).isEqualTo("SYN Second");
        assertThat(campaigns.currentCed()).isEqualTo("2018-02-02");
        mvc.perform(get(PATH + "/history").with(login("ORGA"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("SYN first entry")))
                .andExpect(content().string(containsString("SYN second entry")));
    }

    @Test
    void thePageShowsNoVersion() throws Exception {
        for (var request : List.of(get(PATH), post(PATH).with(csrf()).param("name", ""))) {
            assertThat(mvc.perform(request.with(login("ORGA"))).andReturn().getResponse().getContentAsString())
                    .contains("id=\"f-ced\"").doesNotContain("name=\"version\"");
        }
    }

    private void save(final String name, final String ced, final String entry) throws Exception {
        mvc.perform(post(PATH).with(login("ORGA")).with(csrf()).param("name", name).param("ced", ced)
                .param("historyEntry", entry)).andExpect(status().isSeeOther());
    }

    @Test
    void theHistoryTakesManualEntries() throws Exception {
        mvc.perform(post(PATH + "/history").with(login("ADMIN")).with(csrf()).param("type", "secret")
                        .param("data", "SYN secret note"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("SYN secret note")));
        mvc.perform(post(PATH + "/history").with(login("ADMIN")).with(csrf()).param("type", "secret").param("data", ""))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post(PATH + "/history").with(login("ADMIN")).with(csrf()).header("HX-Request", "true")
                .param("type", "secret").param("data", "")).andExpect(status().isOk());
    }

    @Test
    void everybodyElseIsRefusedAlsoWithARoleOfTheCampaign() throws Exception {
        for (RequestPostProcessor user : new RequestPostProcessor[] {login("JUDGE"), login("COMMANDER"),
                users.get("campaign-scoped").login("ORGA_delphi-council", "JUDGE_delphi-council")}) {
            mvc.perform(get(PATH).with(user)).andExpect(status().isForbidden());
            mvc.perform(post(PATH).with(user).with(csrf()).param("name", "Hijacked").param("ced", "2018-01-01"))
                    .andExpect(status().isForbidden());
            mvc.perform(get(PATH + "/history").with(user)).andExpect(status().isForbidden());
            mvc.perform(get("/missions").with(user)).andExpect(content().string(not(containsString("href=\"/campaign\""))));
            mvc.perform(get("/notes-to-operatives/new").with(user)).andExpect(status().isForbidden());
        }
        mvc.perform(get(PATH)).andExpect(Notices.loginRequired());
        mvc.perform(post(PATH).with(login("ORGA"))).andExpect(status().isForbidden());
    }

    @Test
    void withoutACampaignThePageLeadsBack() throws Exception {
        jdbc.update("UPDATE dcis_campaign SET deleted = now()");
        try {
            mvc.perform(get(PATH).with(login("ORGA"))).andExpect(Notices.notFound());
        } finally {
            jdbc.update("UPDATE dcis_campaign SET deleted = NULL");
        }
    }

    @Test
    void onlyTheGroupsOfTheConfiguredCampaignAreKnownRoles() {
        assertThat(roles.isKnown("orga/delphi-council")).isTrue();
        assertThat(roles.isKnown("judge/delphi-council")).isTrue();
        assertThat(roles.isKnown("orga/other-campaign")).isFalse();
        assertThat(roles.isKnown("admin/delphi-council")).isFalse();
    }

    /** Two saves at the same moment: the second one waits for the row and then finds it changed. */
    @Test
    void twoSavesAtTheSameMomentRefuseTheSecondOne() throws Exception {
        RequestPostProcessor orga = login("ORGA");
        try (ExecutorService other = Executors.newSingleThreadExecutor()) {
            Future<MockHttpServletResponse> second = new TransactionTemplate(transactions).execute(first -> {
                jdbc.update("UPDATE dcis_campaign SET version = version + 1, name = 'SYN First'");
                Future<MockHttpServletResponse> started = other.submit(() -> mvc.perform(post(PATH).with(orga)
                        .with(csrf()).param("name", "SYN Second").param("ced", "2018-02-02")).andReturn().getResponse());
                await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                        "SELECT count(*) FROM pg_locks WHERE NOT granted", Integer.class) > 0);
                return started;
            });

            MockHttpServletResponse response = second.get(30, TimeUnit.SECONDS);
            assertThat(response.getStatus()).isEqualTo(409);
            assertThat(response.getContentAsString()).contains("Changed by another user");
        }
        assertThat(campaigns.current().orElseThrow().getName()).isEqualTo("SYN First");
    }
}
