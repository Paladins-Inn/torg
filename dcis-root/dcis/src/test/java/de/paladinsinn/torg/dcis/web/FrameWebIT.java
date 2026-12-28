/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.message.UserToasts;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.web.model.Notice;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The frame of the pages with the running DCIS (ADR-020, ADR-024, ADR-044, concept {@code accessability.adoc}): the
 * sidebar, the language bar, the live region, the notification in place for an HTMX request that finds nothing, and
 * the tile of a deleted briefing that its commander may not open (finding B7 of to-do 34).
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class FrameWebIT {
    private static final String MISSION_ID = "30000000-0000-4000-8000-000000000001";
    private static final Pattern LOCATION_ID = Pattern.compile("/briefings/([0-9a-f-]{36})");
    private static final String COMMANDER = "it-commander";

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
        users.withRoles(COMMANDER, "COMMANDER");
    }

    private RequestPostProcessor login(final String name, final String... roles) {
        return users.get(name).login(roles);
    }

    private static String sidebar(final String html) {
        int start = html.indexOf("<aside");
        return html.substring(start, html.indexOf("</aside>", start));
    }

    @Test
    void theSidebarLinksTheOwnProfileOnTheNameAndKeepsTheQueryInTheLanguageLinks() throws Exception {
        String html = mvc.perform(get("/operative").queryParam("q", "syn a").queryParam("page", "1")
                        .with(login("frame-player", "PLAYER")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String sidebar = sidebar(html);

        assertThat(sidebar).contains("href=\"/user-profile/me\"><i class=\"bi bi-person-circle me-1\""
                        + " aria-hidden=\"true\"></i><span class=\"torg-profile-name\">frame-player</span>")
                .contains("href=\"/operative?q=syn+a&amp;page=1&amp;lang=de\"")
                .contains("hreflang=\"fr\"").contains("src=\"/torg/flags/es.svg\"")
                .doesNotContain("List User Profiles").doesNotContain("id=\"dcis-language\"");
        assertThat(sidebar.indexOf("id=\"dcis-faction\"")).isLessThan(sidebar.indexOf("dcis-user-block"));
        assertThat(html).contains("<div id=\"dcis-live\" class=\"visually-hidden\" role=\"status\"")
                .doesNotContain("id=\"dcis-status\"");
    }

    @Test
    void theLanguageLinkSwitchesTheLanguageOfThePage() throws Exception {
        mvc.perform(get("/operative").queryParam("lang", "de"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<html lang=\"de\"")))
                .andExpect(content().string(containsString(
                        "class=\"dcis-language-flag active\" href=\"/operative?lang=de\"")));
    }

    @Test
    void anHtmxRequestForAMissingObjectStaysOnItsPage() throws Exception {
        for (String path : new String[] {"/briefings/" + UUID.randomUUID(), "/no-such-page"}) {
            mvc.perform(get(path).with(login("frame-player", "PLAYER")).header("HX-Request", "true")
                            .header("Referer", "http://localhost/briefings"))
                    .andExpect(status().isNotFound())
                    .andExpect(header().string(UserToasts.HX_TRIGGER, containsString("\"code\":\"not-found\"")))
                    .andExpect(header().doesNotExist(NoticeRedirects.HX_REDIRECT))
                    .andExpect(content().string(""));
        }
    }

    @Test
    void theTileOfADeletedBriefingLoadsNoDetailPageForItsCommander() throws Exception {
        MvcResult created = mvc.perform(post("/briefings/new").with(login(COMMANDER, "COMMANDER")).with(csrf())
                        .param("mission", MISSION_ID).param("faction", "delphi-council")
                        .param("date", "2026-03-02").param("hour", "19").param("minute", "00")
                        .param("timeZone", "UTC").param("location", "Invented frame table")
                        .param("maxOperatives", "5").param("reservedPlaces", "0"))
                .andExpect(status().isSeeOther())
                .andReturn();
        Matcher id = LOCATION_ID.matcher(created.getResponse().getHeader("Location"));
        assertThat(id.find()).isTrue();
        String briefing = "/briefings/" + id.group(1);
        mvc.perform(post(briefing + "/delete").with(login(COMMANDER, "COMMANDER")).with(csrf()))
                .andExpect(status().isSeeOther());

        // the commander lists the deleted briefing, but its tile asks with HTMX and shows the toast in place
        mvc.perform(get("/briefings").queryParam("includeDeleted", "true").with(login(COMMANDER, "COMMANDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + briefing + "\" hx-get=\"" + briefing
                        + "\" hx-swap=\"none\" hx-push-url=\"false\"")));
        mvc.perform(get(briefing).with(login(COMMANDER, "COMMANDER")).header("HX-Request", "true"))
                .andExpect(status().isNotFound())
                .andExpect(header().string(UserToasts.HX_TRIGGER, containsString("\"code\":\"not-found\"")));
        // a manager opens the deleted briefing as before
        mvc.perform(get("/briefings").queryParam("includeDeleted", "true").with(login("it-judge", "JUDGE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + briefing + "\">")))
                .andExpect(content().string(not(containsString("hx-get=\"" + briefing + "\""))));
    }
}
