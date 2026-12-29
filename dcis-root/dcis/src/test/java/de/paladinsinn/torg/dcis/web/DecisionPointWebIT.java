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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.DecisionPointTestData.HOME;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.OTHER;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_FROM;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_TO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The pages of the decision points (ADR-062) for every role, anonymous visitors included: the list and the rated
 * decision points are public with the tabs Details, Missions, and Evaluation (D5, D6, F44); an unrated decision point
 * answers like a missing one; judges read everything; orga and admins create, change, rate, delete, and restore. Also
 * the tiles of the home page and the XP balance of the factions. Every decision point of a test is removed afterwards
 * and the XP balances are restored.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class DecisionPointWebIT {
    private static final String LIST = "/history";
    private static final String NOT_FOUND = "/?notice=not-found";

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
        return users.get("decision-points-" + role.toLowerCase(java.util.Locale.ROOT)).login(role);
    }

    private String page(final String path, final RequestPostProcessor login) throws Exception {
        var request = get(path);
        if (login != null) {
            request.with(login);
        }
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void anonymousVisitorsSeeRatedDecisionPointsWithTheirEvaluationAndNothingOfUnratedOnes() throws Exception {
        UUID rated = data.insert("Rated " + run, SEED_FROM, SEED_TO, true, HOME, OTHER);
        UUID unrated = data.insert("Unrated " + run, SEED_FROM, SEED_TO, false, HOME);

        MvcResult list = mvc.perform(get(LIST).queryParam("q", run)).andExpect(status().isOk()).andReturn();
        assertThat(list.getResponse().getContentAsString()).contains("Rated " + run).doesNotContain("Unrated " + run)
                .contains("href=\"/history/" + rated + "\"").doesNotContain("New world history");
        assertThat(list.getRequest().getSession(false)).isNull();

        String detail = page(LIST + "/" + rated, null);
        assertThat(detail).contains("Rated " + run, "<h2>Synthetic world history</h2>", "XP of the factions")
                .contains("id=\"dcis-tab-missions\"", "id=\"dcis-tab-evaluation\"", DecisionPointTestData.SEED_MISSION)
                .contains("role=\"img\"", "aria-labelledby=\"dcis-chart-debriefs-" + rated)
                .contains("data-key=\"without-result\"", "Without result")
                .doesNotContain("id=\"dcis-tab-reports\"", "id=\"dcis-tab-rows\"", "id=\"dcis-tab-operatives\"",
                        "id=\"dcis-tab-notes\"", "/edit\"", "/rate\"");
        // The awards: 2 XP and a balance of 12 for the first faction, 5 and 15 for the second.
        assertThat(detail).contains(">12<", ">15<");

        mvc.perform(get(LIST + "/" + unrated)).andExpect(status().isSeeOther())
                .andExpect(header().string("Location", NOT_FOUND));
        mvc.perform(get(LIST + "/" + unrated + "/missions")).andExpect(status().isSeeOther());
        mvc.perform(get(LIST + "/" + UUID.randomUUID())).andExpect(status().isSeeOther())
                .andExpect(header().string("Location", NOT_FOUND));
        // The secret lists need a login, and a reader without a reading role still gets the details only.
        mvc.perform(get(LIST + "/" + rated + "/rows")).andExpect(status().is3xxRedirection());
        mvc.perform(get(LIST + "/" + rated + "/missions").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-dp-missions\"")))
                .andExpect(content().string(not(containsString("<html"))));
    }

    @Test
    void handlersAndCommandersSeeTheSameAsAnonymousVisitors() throws Exception {
        UUID rated = data.insert("Rated " + run, SEED_FROM, SEED_TO, true, HOME);
        UUID unrated = data.insert("Unrated " + run, SEED_FROM, SEED_TO, false, HOME);

        for (String role : List.of("HANDLER", "COMMANDER", "PLAYER")) {
            String detail = page(LIST + "/" + rated + "/rows", login(role));
            assertThat(detail).as(role).contains("id=\"dcis-tab-evaluation\"")
                    .doesNotContain("id=\"dcis-tab-rows\"", "id=\"dcis-pane-operatives\"", "/rate\"");
            mvc.perform(get(LIST + "/" + unrated).with(login(role))).andExpect(Notices.notFound());
            mvc.perform(get(LIST + "/" + rated + "/operatives").header("HX-Request", "true").with(login(role)))
                    .andExpect(status().isForbidden());
            mvc.perform(get(LIST + "/new").with(login(role))).andExpect(status().isForbidden());
        }
    }

    @Test
    void judgesReadEveryTabOfAnUnratedDecisionPointButChangeNothing() throws Exception {
        UUID unrated = data.insert("Judged " + run, SEED_FROM, SEED_TO, false, HOME);

        String detail = page(LIST + "/" + unrated, login("JUDGE"));
        assertThat(detail).contains("Judged " + run, "id=\"dcis-tab-reports\"", "id=\"dcis-tab-notes\"",
                        "id=\"dcis-tab-rows\"", "id=\"dcis-tab-operatives\"", "Due")
                .doesNotContain("/edit\"", "/rate\"", "dcis-delete-modal");

        String rows = mvc.perform(get(LIST + "/" + unrated + "/rows").queryParam("source", "report")
                        .queryParam("outcome", "failed").header("HX-Request", "true").with(login("JUDGE")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(rows).contains("id=\"dcis-dp-rows\"", "data-outcome=\"failed\"")
                .doesNotContain("data-outcome=\"good\"", "<html");
        String operatives = page(LIST + "/" + unrated + "/operatives?outcome=outstanding", login("JUDGE"));
        assertThat(operatives).contains("Outstanding success").contains("class=\"nav-link active\" id=\"dcis-tab-operatives\"");
        String reports = page(LIST + "/" + unrated + "?tab=reports&page=1", login("JUDGE"));
        assertThat(reports).contains("id=\"dcis-dp-reports\"");
        String notes = mvc.perform(get(LIST + "/" + unrated + "/notes").header("HX-Request", "true")
                .with(login("JUDGE"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(notes).contains("id=\"dcis-dp-notes\"");
        mvc.perform(get(LIST + "/" + unrated + "/edit").with(login("JUDGE"))).andExpect(status().isForbidden());
        mvc.perform(post(LIST + "/" + unrated + "/delete").with(login("JUDGE")).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void orgaCreatesEditsRatesDeletesAndRestoresADecisionPoint() throws Exception {
        String name = "Web point " + run;
        mvc.perform(get(LIST + "/new").with(login("ORGA"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"earliestStart\" type=\"date\"")));

        // Invalid first: no name and an image that is not stored.
        mvc.perform(multipart(LIST + "/new").with(login("ORGA")).with(csrf())
                        .param("shortDescription", "Invented.").param("earliestStart", "2027-01-01")
                        .param("target", "2099-06-30").param("factions", HOME)
                        .param("image", "/images/" + UUID.randomUUID()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("alert-danger")));

        MvcResult created = mvc.perform(multipart(LIST + "/new").with(login("ORGA")).with(csrf())
                        .param("name", name).param("shortDescription", "Invented decision point.")
                        .param("longText", "Invented *history*.").param("earliestStart", "2026-01-01")
                        .param("target", "2099-06-30").param("factions", HOME).param("factions", OTHER))
                .andExpect(status().isSeeOther()).andReturn();
        String location = created.getResponse().getHeader("Location");
        UUID id = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        data.remember(id);

        String detail = page(LIST + "/" + id, login("ORGA"));
        assertThat(detail).contains(name, "Open", "/edit\"", "dcis-delete-modal").doesNotContain("/rate\"");

        String form = page(LIST + "/" + id + "/edit", login("ADMIN"));
        assertThat(form).contains("value=\"" + name + "\"", "value=\"2099-06-30\"");
        assertThat(form).contains("name=\"shownRated\" value=\"false\"", "name=\"shownFactions\" value=\"" + HOME)
                .doesNotContain("name=\"version\"");
        mvc.perform(multipart(LIST + "/" + id + "/edit").with(login("ADMIN")).with(csrf())
                        .param("shownRated", "false").param("shownFactions", HOME, OTHER).param("name", name + " changed")
                        .param("shortDescription", "Changed.").param("longText", "Changed history.")
                        .param("earliestStart", "2026-01-01").param("target", "2099-06-30").param("factions", HOME)
                        .param("historyEntry", "SYN edited"))
                .andExpect(status().isSeeOther());

        data.move(id, SEED_FROM, Instant.now().minus(1, ChronoUnit.DAYS));
        String rating = page(LIST + "/" + id + "/rate", login("ORGA"));
        assertThat(rating).contains("name=\"expectedLongText\" value=\"Changed history.\"",
                "The rating publishes this story", "<p>Changed history.</p>");
        assertThat(rating.indexOf("<p>Changed history.</p>")).isLessThan(rating.indexOf("name=\"historyEntry\""));
        // The user read an older text: the page shows the new one and keeps the input.
        String unread = mvc.perform(post(LIST + "/" + id + "/rate").with(login("ORGA")).with(csrf())
                        .param("expectedLongText", "Invented *history*.").param("xp." + HOME, "4")
                        .param("historyEntry", "SYN kept"))
                .andExpect(status().isConflict()).andReturn().getResponse().getContentAsString();
        assertThat(unread).contains("Read the new text below", "<p>Changed history.</p>", "value=\"SYN kept\"",
                "name=\"xp." + HOME + "\"", "value=\"4\"", "href=\"#dcis-rating-story\"");
        assertThat(rating).contains("name=\"xp." + HOME + "\"").doesNotContain("name=\"xp." + OTHER + "\"");
        mvc.perform(post(LIST + "/" + id + "/rate").with(login("ORGA")).with(csrf())
                        .param("expectedLongText", "Changed history.").param("xp." + HOME, "many"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post(LIST + "/" + id + "/rate").with(login("ORGA")).with(csrf())
                        .param("expectedLongText", "Changed history.").param("xp." + HOME, "200000"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("XP of Delphi Council")));
        mvc.perform(post(LIST + "/" + id + "/rate").with(login("ORGA")).with(csrf())
                        .param("expectedLongText", "Changed history.").param("xp." + HOME, "4").param("historyEntry", "SYN rated"))
                .andExpect(status().isSeeOther());
        // A second submit of the same form showed no rating: it books nothing.
        mvc.perform(post(LIST + "/" + id + "/rate").with(login("ORGA")).with(csrf()).param("xp." + HOME, "4")
                        .param("expectedLongText", "Changed history."))
                .andExpect(status().isConflict());
        assertThat(page(LIST + "/" + id + "/rate", login("ORGA")))
                .contains("name=\"expectedXp." + HOME + "\" value=\"4\"").doesNotContain("name=\"version\"");
        assertThat(page(LIST + "/" + id, null)).contains(name + " changed", "Rated");

        mvc.perform(post(LIST + "/" + id + "/delete").with(login("ORGA")).with(csrf()))
                .andExpect(status().isSeeOther());
        mvc.perform(get(LIST + "/" + id)).andExpect(status().isSeeOther());
        assertThat(page(LIST + "/" + id, login("ORGA"))).contains("dcis-restore-modal");
        assertThat(page(LIST + "?includeDeleted=true&q=" + run, login("ORGA"))).contains(name + " changed");
        mvc.perform(post(LIST + "/" + id + "/restore").with(login("ADMIN")).with(csrf()))
                .andExpect(status().isSeeOther());
        assertThat(page(LIST + "/" + id, null)).contains(name + " changed");
    }

    @Test
    void theHomePageShowsTheRatedDecisionPointsOfTheFaction() throws Exception {
        data.insert("Home rated " + run, SEED_FROM, SEED_TO, true, HOME);
        data.insert("Home unrated " + run, SEED_FROM, SEED_TO, false, HOME);
        data.insert("Elsewhere " + run, SEED_FROM, SEED_TO, true, OTHER);

        String home = page("/", null);
        assertThat(home).contains("id=\"dcis-home-decision-points\"", "Home rated " + run)
                .doesNotContain("Home unrated " + run, "Elsewhere " + run);
        assertThat(page("/", null)).contains("href=\"/history\"");
    }

    @Test
    void theFactionsShowTheirXpAndJudgesChangeIt() throws Exception {
        assertThat(page("/factions", null)).contains("data-xp");
        String detail = page("/factions/" + HOME, null);
        assertThat(detail).contains("id=\"dcis-faction-xp\"").doesNotContain("name=\"balance\"");
        assertThat(page("/factions/" + HOME, login("HANDLER"))).doesNotContain("name=\"balance\"");
        assertThat(page("/factions/" + HOME, login("JUDGE"))).contains("name=\"balance\"");

        mvc.perform(post("/factions/" + HOME + "/xp").with(login("HANDLER")).with(csrf()).param("balance", "5"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/factions/" + HOME + "/xp").with(login("JUDGE")).with(csrf()).param("balance", "lots"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post("/factions/" + HOME + "/xp").with(login("JUDGE")).with(csrf()).param("balance", "-4"))
                .andExpect(status().isUnprocessableContent());
        Integer balance = jdbc.queryForObject("select coalesce(max(balance), 0) from dcis_faction_xp where faction_id = "
                + "(select id from dcis_faction where slug = ?)", Integer.class, HOME);
        mvc.perform(post("/factions/" + HOME + "/xp").with(login("JUDGE")).with(csrf()).param("balance", "4711")
                        .param("expectedBalance", String.valueOf(balance))
                        .param("historyEntry", "SYN XP set by the judge"))
                .andExpect(status().isSeeOther());
        assertThat(page("/factions/" + HOME, null)).contains("4,711");
    }

    @Test
    void aRefusedRatingNamesItsErrorsAtTheXpOfTheFactions() throws Exception {
        UUID id = data.insert("Refused " + run, SEED_FROM, SEED_TO, false, HOME, OTHER);
        String text = jdbc.queryForObject("select long_text from dcis_decision_point where id = ?", String.class, id);

        String notANumber = mvc.perform(post(LIST + "/" + id + "/rate").with(login("ORGA")).with(csrf())
                        .param("expectedLongText", text).param("xp." + HOME, "many").param("xp." + OTHER, "1"))
                .andExpect(status().isUnprocessableContent()).andReturn().getResponse().getContentAsString();
        assertThat(RefusedForms.fields(notANumber)).containsExactly("f-xp-" + HOME);

        String outOfRange = mvc.perform(post(LIST + "/" + id + "/rate").with(login("ORGA")).with(csrf())
                        .param("expectedLongText", text).param("xp." + HOME, "1").param("xp." + OTHER, "200000"))
                .andExpect(status().isUnprocessableContent()).andReturn().getResponse().getContentAsString();
        assertThat(RefusedForms.fields(outOfRange)).containsExactly("f-xp-" + OTHER);
    }
}
