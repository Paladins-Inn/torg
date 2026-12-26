/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.DecisionPointTestData;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static de.paladinsinn.torg.dcis.DecisionPointTestData.HOME;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.OTHER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The timeline of the decision points (ADR-062) with the real security chain and database: it is public, it shows
 * the decision points that the list shows to the reader (rated ones for anonymous visitors and handlers, all for
 * judges, orga, and admins), never deleted ones, in chronological order, and each entry links to its detail page with
 * one badge per distinct faction logo. Every decision point of a test is removed afterwards.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class DecisionPointTimelineWebIT {
    private static final String TIMELINE = "/history/timeline";
    private static final String SYNTHETIC = "synthetic-faction";
    private static final Instant EARLY = Instant.parse("2026-02-01T12:00:00Z");
    private static final Instant LATE = Instant.parse("2026-03-01T12:00:00Z");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private UserProfileLogin profileLogin;

    private MockMvc mvc;
    private TestUserProfiles.Users users;
    private DecisionPointTestData data;
    private String run;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
        data = new DecisionPointTestData(jdbc);
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void cleanUp() {
        data.cleanUp();
    }

    private RequestPostProcessor login(final String role) {
        return users.get("timeline-" + role.toLowerCase(Locale.ROOT)).login(role);
    }

    private String timeline(final RequestPostProcessor login) throws Exception {
        MockHttpServletRequestBuilder request = get(TIMELINE);
        if (login != null) {
            request.with(login);
        }
        MvcResult result = mvc.perform(request).andExpect(status().isOk()).andReturn();
        return result.getResponse().getContentAsString();
    }

    /** The HTML of the entry of a decision point, from its list item to the end of the item. */
    private static String entry(final String html, final UUID id) {
        Matcher matcher = Pattern.compile("<li[^>]*data-id=\"" + id + "\".*?</li>", Pattern.DOTALL).matcher(html);
        assertThat(matcher.find()).as("entry of %s", id).isTrue();
        return matcher.group();
    }

    private static int count(final String html, final String part) {
        return html.split(Pattern.quote(part), -1).length - 1;
    }

    @Test
    void anonymousVisitorsSeeOnlyTheRatedDecisionPointsInChronologicalOrder() throws Exception {
        UUID late = data.insert("Late " + run, EARLY.minusSeconds(86_400), LATE, true, HOME, OTHER);
        UUID early = data.insert("Early " + run, EARLY.minusSeconds(86_400), EARLY, true, HOME, SYNTHETIC);
        UUID unrated = data.insert("Unrated " + run, EARLY.minusSeconds(86_400), EARLY, false, HOME);
        UUID removed = data.insert("Removed " + run, EARLY.minusSeconds(86_400), EARLY, true, HOME);
        data.delete(removed);

        MvcResult result = mvc.perform(get(TIMELINE)).andExpect(status().isOk()).andReturn();
        String html = result.getResponse().getContentAsString();

        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(html).contains("<ol class=\"dcis-timeline-entries\">", "Early " + run, "Late " + run)
                .doesNotContain("Unrated " + run, "Removed " + run, "/rate\"", "New decision point");
        assertThat(html.indexOf("data-id=\"" + early + "\"")).isLessThan(html.indexOf("data-id=\"" + late + "\""));
        String first = entry(html, early);
        assertThat(first).contains("href=\"/history/" + early + "\"", "aria-label=\"Early " + run + ", 1 Feb 2026\"",
                "<time datetime=\"2026-02-01\">1 Feb 2026</time>", "dcis-cosm-core-earth");
        // Both factions use the logo of their cosm: one badge that names both.
        assertThat(count(first, "<img class=\"dcis-timeline-badge\"")).isEqualTo(1);
        assertThat(first).contains("loading=\"lazy\"", "width=\"20\"", "height=\"20\"");
        assertThat(count(entry(html, late), "<img class=\"dcis-timeline-badge\"")).isEqualTo(2);
        assertThat(html).doesNotContain("data-id=\"" + unrated + "\"");
    }

    @Test
    void handlersAndCommandersSeeWhatAnonymousVisitorsSee() throws Exception {
        UUID unrated = data.insert("Unrated " + run, EARLY.minusSeconds(86_400), EARLY, false, HOME);
        UUID rated = data.insert("Rated " + run, EARLY.minusSeconds(86_400), EARLY, true, OTHER);

        for (String role : List.of("HANDLER", "COMMANDER", "PLAYER")) {
            String html = timeline(login(role));
            assertThat(html).as(role).contains("data-id=\"" + rated + "\"")
                    .doesNotContain("data-id=\"" + unrated + "\"");
        }
    }

    @Test
    void judgesOrgaAndAdminsSeeTheUnratedDecisionPointsWithTheirStateButNoDeletedOnes() throws Exception {
        UUID unrated = data.insert("Unrated " + run, EARLY.minusSeconds(86_400), Instant.parse("2099-01-01T00:00:00Z"),
                false, HOME);
        UUID removed = data.insert("Removed " + run, EARLY.minusSeconds(86_400), EARLY, true, HOME);
        data.delete(removed);

        for (String role : List.of("JUDGE", "ORGA", "ADMIN")) {
            String html = timeline(login(role));
            assertThat(entry(html, unrated)).as(role).contains("<span class=\"dcis-timeline-state\">Open</span>");
            assertThat(html).as(role).doesNotContain("data-id=\"" + removed + "\"", "/rate\"");
        }
    }

    @Test
    void theListLinksTheTimelineAndAnEmptyTimelineShowsAText() throws Exception {
        data.insert("Unrated " + run, EARLY.minusSeconds(86_400), EARLY, false, HOME);

        assertThat(timeline(null)).contains("id=\"dcis-timeline-empty\"").doesNotContain("dcis-timeline-entries");
        String list = mvc.perform(get("/history")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        assertThat(list).contains("href=\"" + TIMELINE + "\"");
    }
}
