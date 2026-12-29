/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import de.paladinsinn.torg.dcis.DecisionPointTestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.DecisionPointTestData.HOME;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.OTHER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The decision point resource and the XP accounts of the factions against their authoritative OpenAPI contracts
 * (ADR-006, ADR-007, ADR-062): anonymous callers, players, handlers, judges, and the roles {@code ORGA} and
 * {@code ADMIN}, with bearer tokens of the shared test decoder. All test contexts share one database: every decision
 * point a test creates is removed afterwards, and the XP balances are restored.
 */
class DecisionPointsApiContractIT extends BearerTokenApiTestSupport {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "decision-points-api.openapi.yaml").toAbsolutePath().normalize();
    private static final Path FACTIONS = Path.of("src", "test", "resources", "contracts",
            "factions-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/history";
    private static final String UTC = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";

    private static OpenApiContract contract;
    private static OpenApiContract factionContract;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private String run;
    private DecisionPointTestData data;

    @BeforeAll
    static void loadContracts() {
        contract = OpenApiContract.load(SPECIFICATION);
        factionContract = OpenApiContract.load(FACTIONS);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
        data = new DecisionPointTestData(jdbc);
    }

    @AfterEach
    void cleanUp() {
        data.cleanUp();
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(final B request, final String role) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + role + "_" + role);
    }

    private static String body(final String name, final String extra) {
        return "{\"name\":\"" + name + "\",\"shortDescription\":\"Invented decision point.\","
                + "\"longText\":\"Invented **world history**.\",\"earliestStart\":\"2027-01-01T00:00:00+01:00\","
                + "\"target\":\"2099-06-30T23:00:00+02:00\",\"factions\":[\"" + HOME + "\"]" + extra + "}";
    }

    private MockHttpServletResponse call(final RequestBuilder request, final int status) throws Exception {
        return call(contract, request, status);
    }

    /** Performs the request, checks the status and validates the response against the contract. */
    private MockHttpServletResponse call(final OpenApiContract against, final RequestBuilder request, final int status)
            throws Exception {
        var result = mvc.perform(request).andReturn();
        MockHttpServletResponse response = result.getResponse();
        String path = result.getRequest().getRequestURI();
        assertThat(response.getStatus()).as("status of %s: %s", path, response.getContentAsString()).isEqualTo(status);
        ContractResponse.Builder builder = ContractResponse.status(response.getStatus());
        if (response.getContentType() != null) {
            builder.contentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            builder.body(response.getContentAsString());
        }
        for (String header : response.getHeaderNames()) {
            builder.header(header, response.getHeaders(header).toArray(String[]::new));
        }
        List<String> violations = against.validateResponse(path, result.getRequest().getMethod(), builder.build());
        assertThat(violations).as("contract violations of %s %s", path, response.getContentAsString()).isEmpty();
        return response;
    }

    private String create(final String role, final String name) throws Exception {
        MockHttpServletResponse response = call(bearer(post(BASE), role).contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content(body(name, "")), 201);
        String id = JsonPath.read(response.getContentAsString(), "$.id");
        data.remember(UUID.fromString(id));
        assertThat(response.getHeader(HttpHeaders.LOCATION)).endsWith(BASE + "/" + id);
        return id;
    }

    private List<String> listedNames(final String role, final boolean includeDeleted) throws Exception {
        var request = get(BASE).queryParam("q", run).queryParam("includeDeleted", String.valueOf(includeDeleted))
                .queryParam("size", "100");
        return JsonPath.read(call(role == null ? request : bearer(request, role), 200).getContentAsString(),
                "$.content[*].name");
    }

    @Test
    void theSpecificationsAreValid() {
        assertThat(contract.problems()).isEmpty();
        assertThat(factionContract.problems()).isEmpty();
    }

    @Test
    void anonymousCallersReadRatedDecisionPointsOnly() throws Exception {
        UUID rated = data.insert("Rated " + run, DecisionPointTestData.SEED_FROM, DecisionPointTestData.SEED_TO, true,
                HOME, OTHER);
        UUID unrated = data.insert("Unrated " + run, DecisionPointTestData.SEED_FROM, DecisionPointTestData.SEED_TO,
                false, HOME);

        assertThat(listedNames(null, false)).containsExactly("Rated " + run);
        String detail = call(get(BASE + "/" + rated).accept(MEDIA_TYPE), 200).getContentAsString();
        assertThat((String) JsonPath.read(detail, "$.state")).isEqualTo("rated");
        assertThat((String) JsonPath.read(detail, "$.earliestStart")).isEqualTo("2026-01-01T00:00:00Z");
        assertThat((String) JsonPath.read(detail, "$.rated")).matches(UTC);
        assertThat((List<String>) JsonPath.read(detail, "$.awards[*].faction")).containsExactly(HOME, OTHER);
        assertThat((List<Integer>) JsonPath.read(detail, "$.awards[*].xp")).containsExactly(2, 5);
        assertThat((List<Integer>) JsonPath.read(detail, "$.awards[*].balanceAfter")).containsExactly(12, 15);

        String evaluation = call(get(BASE + "/" + rated + "/evaluation"), 200).getContentAsString();
        assertThat((Integer) JsonPath.read(evaluation, "$.debriefTotal")).isGreaterThanOrEqualTo(1);
        assertThat((List<String>) JsonPath.read(evaluation, "$.debriefs[*].outcome"))
                .containsExactly("failed", "success", "good", "outstanding");
        assertThat((List<String>) JsonPath.read(evaluation, "$.reports[*].outcome"))
                .containsExactly("failed", "success", "good", "outstanding");
        String missions = call(get(BASE + "/" + rated + "/missions"), 200).getContentAsString();
        assertThat((List<String>) JsonPath.read(missions, "$.content[*].name"))
                .contains(DecisionPointTestData.SEED_MISSION);

        // An unrated decision point answers like a missing one.
        call(get(BASE + "/" + unrated), 404);
        call(get(BASE + "/" + unrated + "/evaluation"), 404);
        call(get(BASE + "/" + unrated + "/missions"), 404);
        call(get(BASE + "/30000000-0000-4000-8000-0000000000fd"), 404);
        call(bearer(get(BASE + "/" + unrated), "handler"), 404);
        call(bearer(get(BASE + "/" + unrated), "commander"), 404);
        // The rows and the operatives need a login and a reading role.
        call(get(BASE + "/" + rated + "/outcomes"), 401);
        call(get(BASE + "/" + rated + "/operatives"), 401);
        call(bearer(get(BASE + "/" + rated + "/outcomes"), "handler"), 403);
        call(bearer(get(BASE + "/" + rated + "/operatives"), "player"), 403);
        call(bearer(get(BASE + "/" + unrated + "/outcomes"), "handler"), 404);
        call(get(BASE).queryParam("includeDeleted", "true"), 403);
        call(get(BASE).queryParam("state", "sometime"), 400);
        call(get(BASE).queryParam("faction", "unknown-faction"), 404);
    }

    @Test
    void judgesReadEverythingAndFilterTheRowsAndOperatives() throws Exception {
        UUID unrated = data.insert("Judged " + run, DecisionPointTestData.SEED_FROM, DecisionPointTestData.SEED_TO,
                false, HOME);

        assertThat(listedNames("judge", false)).containsExactly("Judged " + run);
        String filtered = call(bearer(get(BASE).queryParam("q", run).queryParam("state", "due")
                .queryParam("faction", HOME), "judge"), 200).getContentAsString();
        assertThat((List<String>) JsonPath.read(filtered, "$.content[*].state")).containsExactly("due");
        call(bearer(get(BASE + "/" + unrated), "judge"), 200);

        String rows = call(bearer(get(BASE + "/" + unrated + "/outcomes"), "judge"), 200).getContentAsString();
        assertThat((List<String>) JsonPath.read(rows, "$.content[*].source")).contains("mission", "report");
        assertThat((List<String>) JsonPath.read(rows, "$.content[*].date")).allMatch(date -> date.matches(UTC));
        String reports = call(bearer(get(BASE + "/" + unrated + "/outcomes").queryParam("source", "report")
                .queryParam("outcome", "failed"), "judge"), 200).getContentAsString();
        assertThat((List<String>) JsonPath.read(reports, "$.content[*].outcome")).isNotEmpty().containsOnly("failed");

        String operatives = call(bearer(get(BASE + "/" + unrated + "/operatives"), "admin"), 200)
                .getContentAsString();
        assertThat((Integer) JsonPath.read(operatives, "$.totalElements")).isGreaterThanOrEqualTo(1);
        // The outcome filters the success level of the operative itself (F28): the debrief says GOOD, the operative
        // OUTSTANDING.
        String outstanding = call(bearer(get(BASE + "/" + unrated + "/operatives").queryParam("outcome", "outstanding")
                .queryParam("source", "mission"), "orga"), 200).getContentAsString();
        assertThat((List<String>) JsonPath.read(outstanding, "$.content[*].success")).isNotEmpty()
                .containsOnly("outstanding");
        assertThat((List<String>) JsonPath.read(outstanding, "$.content[*].row.outcome")).containsOnly("good");
        call(bearer(get(BASE + "/" + unrated + "/operatives").queryParam("outcome", "great"), "judge"), 400);
    }

    @Test
    void orgaCreatesChangesRatesDeletesAndRestoresADecisionPoint() throws Exception {
        String name = "API Point " + run;
        String id = create("orga", name);

        call(get(BASE + "/" + id), 404);
        String detail = call(bearer(get(BASE + "/" + id), "judge"), 200).getContentAsString();
        assertThat((String) JsonPath.read(detail, "$.state")).isEqualTo("open");
        assertThat((String) JsonPath.read(detail, "$.earliestStart")).isEqualTo("2026-12-31T23:00:00Z");
        assertThat((String) JsonPath.read(detail, "$.target")).isEqualTo("2099-06-30T21:00:00Z");
        assertThat(detail).doesNotContain("\"version\"");

        // A judge changes nothing.
        call(bearer(put(BASE + "/" + id), "judge").contentType(MEDIA_TYPE).content(body(name, "")), 403);
        String changed = call(bearer(put(BASE + "/" + id), "admin").contentType(MEDIA_TYPE)
                .content(body(name, ",\"factions\":[\"" + HOME + "\",\"" + OTHER
                        + "\"],\"historyEntry\":\"SYN changed\"")), 200).getContentAsString();
        assertThat((List<String>) JsonPath.read(changed, "$.factions")).containsExactly(HOME, OTHER);
        // The last change wins.
        call(bearer(put(BASE + "/" + id), "orga").contentType(MEDIA_TYPE)
                .content(body(name, ",\"factions\":[\"" + HOME + "\",\"" + OTHER + "\"]")), 200);

        // Not due yet: the first rating is refused.
        MockHttpServletResponse early = call(bearer(put(BASE + "/" + id + "/rating"), "orga").contentType(MEDIA_TYPE)
                .content("{\"expectedLongText\":\"Invented **world history**.\",\"xp\":{\"" + HOME + "\":3,\"" + OTHER + "\":4}}"), 422);
        assertThat((List<String>) JsonPath.read(early.getContentAsString(), "$.violations[*].code"))
                .contains("violation.decision-point-not-due");

        data.move(UUID.fromString(id), DecisionPointTestData.SEED_FROM,
                Instant.now().minus(1, ChronoUnit.DAYS));
        int before = JsonPath.read(call(factionContract, get("/api/faction/" + HOME + "/xp"), 200)
                .getContentAsString(), "$.balance");
        // The rating publishes the long text: another text, or none, is refused.
        for (String read : List.of(",\"expectedLongText\":\"SYN older text\"", "")) {
            String unread = call(bearer(put(BASE + "/" + id + "/rating"), "orga").contentType(MEDIA_TYPE)
                    .content("{\"xp\":{\"" + HOME + "\":3,\"" + OTHER + "\":4}" + read + "}"), 409)
                    .getContentAsString();
            assertThat((String) JsonPath.read(unread, "$.detail")).contains("Read the new text");
        }
        String rated = call(bearer(put(BASE + "/" + id + "/rating"), "orga").contentType(MEDIA_TYPE)
                .content("{\"expectedLongText\":\"Invented **world history**.\",\"xp\":{\"" + HOME + "\":3,\"" + OTHER + "\":4},\"historyEntry\":\"SYN rated\"}"), 200)
                .getContentAsString();
        assertThat((String) JsonPath.read(rated, "$.state")).isEqualTo("rated");
        assertThat((List<Integer>) JsonPath.read(rated, "$.awards[*].xp")).containsExactly(3, 4);
        assertThat((List<Integer>) JsonPath.read(rated, "$.awards[0:1].balanceAfter")).containsExactly(before + 3);
        call(get(BASE + "/" + id), 200);
        // The repeated request names no present rating: it books nothing.
        call(bearer(put(BASE + "/" + id + "/rating"), "orga").contentType(MEDIA_TYPE)
                .content("{\"expectedLongText\":\"Invented **world history**.\",\"xp\":{\"" + HOME + "\":3,\"" + OTHER + "\":4}}"), 409);

        // A new rating that would make a balance negative is refused (F45).
        jdbc.update("update dcis_faction_xp set balance = 1 where faction_id = (select id from dcis_faction"
                + " where slug = ?)", HOME);
        MockHttpServletResponse negative = call(bearer(put(BASE + "/" + id + "/rating"), "admin")
                .contentType(MEDIA_TYPE).content("{\"expectedLongText\":\"Invented **world history**.\",\"xp\":{\"" + HOME + "\":0,\"" + OTHER
                        + "\":4},\"expectedXp\":{\"" + HOME + "\":3,\"" + OTHER + "\":4}}"), 422);
        assertThat((List<String>) JsonPath.read(negative.getContentAsString(), "$.violations[*].field"))
                .containsExactly("xp." + HOME);
        assertThat((List<String>) JsonPath.read(negative.getContentAsString(), "$.violations[*].code"))
                .containsExactly("violation.xp-negative");

        call(bearer(delete(BASE + "/" + id), "judge"), 403);
        call(bearer(delete(BASE + "/" + id), "orga"), 204);
        call(get(BASE + "/" + id), 404);
        String deleted = call(bearer(get(BASE + "/" + id).queryParam("includeDeleted", "true"), "judge"), 200)
                .getContentAsString();
        assertThat((String) JsonPath.read(deleted, "$.deletedAt")).matches(UTC);
        assertThat(listedNames("orga", true)).contains(name);
        call(bearer(delete(BASE + "/" + id), "admin"), 204);
        call(bearer(post(BASE + "/" + id + "/restore"), "handler"), 403);
        String restored = call(bearer(post(BASE + "/" + id + "/restore"), "admin"), 200).getContentAsString();
        assertThat((Boolean) JsonPath.read(restored, "$.deleted")).isFalse();
        call(bearer(post(BASE + "/30000000-0000-4000-8000-0000000000fc/restore"), "admin"), 404);
        assertThat(jdbc.queryForList("select data from history_entry where owner_id = ? order by created",
                String.class, UUID.fromString(id))).contains("Created world history", "SYN changed", "SYN rated",
                "Deleted world history", "Restored world history");
    }

    @Test
    void invalidDecisionPointsAreUnprocessable() throws Exception {
        MockHttpServletResponse german = call(bearer(post(BASE), "orga").contentType(MEDIA_TYPE)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "de").content("{\"name\":\"\",\"factions\":[]}"), 422);
        assertThat(german.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat((String) JsonPath.read(german.getContentAsString(), "$.title"))
                .isEqualTo("Ungültiger Decision Point");
        assertThat((List<String>) JsonPath.read(german.getContentAsString(), "$.violations[*].field"))
                .contains("name", "shortDescription", "factions");
        MockHttpServletResponse image = call(bearer(post(BASE), "orga").contentType(MEDIA_TYPE)
                .content(body("Image " + run, ",\"image\":\"" + UUID.randomUUID() + "\"")), 422);
        assertThat((List<String>) JsonPath.read(image.getContentAsString(), "$.violations[*].code"))
                .containsExactly("violation.image-url");
        call(bearer(post(BASE), "orga").contentType(MEDIA_TYPE).content("{not json"), 400);
        call(bearer(post(BASE), "judge").contentType(MEDIA_TYPE).content(body("Denied " + run, "")), 403);
        call(post(BASE).contentType(MEDIA_TYPE).content(body("Denied " + run, "")), 401);
        assertThat(listedNames("orga", true)).isEmpty();
    }

    @Test
    void theFactionsCarryTheirXpBalanceAndJudgesSetIt() throws Exception {
        String list = call(factionContract, get("/api/faction").queryParam("size", "100"), 200).getContentAsString();
        assertThat((List<Integer>) JsonPath.read(list, "$.content[*].xp")).isNotEmpty()
                .allMatch(balance -> balance >= 0);
        String account = call(factionContract, get("/api/faction/" + HOME + "/xp"), 200).getContentAsString();
        int balance = JsonPath.read(account, "$.balance");
        assertThat(account).doesNotContain("\"version\"");
        assertThat((Integer) JsonPath.read(call(factionContract, get("/api/faction/" + HOME), 200)
                .getContentAsString(), "$.xp")).isEqualTo(balance);

        String body = "{\"balance\":" + (balance + 7) + ",\"historyEntry\":\"SYN XP correction\""
                + ",\"expectedBalance\":" + balance + "}";
        call(factionContract, put("/api/faction/" + HOME + "/xp").contentType(MEDIA_TYPE).content(body), 401);
        call(factionContract, bearer(put("/api/faction/" + HOME + "/xp"), "handler").contentType(MEDIA_TYPE)
                .content(body), 403);
        String changed = call(factionContract, bearer(put("/api/faction/" + HOME + "/xp"), "judge")
                .contentType(MEDIA_TYPE).content(body), 200).getContentAsString();
        assertThat((Integer) JsonPath.read(changed, "$.balance")).isEqualTo(balance + 7);
        assertThat((String) JsonPath.read(changed, "$.modified")).matches(UTC);
        call(factionContract, bearer(put("/api/faction/" + HOME + "/xp"), "orga").contentType(MEDIA_TYPE)
                .content(body), 409);
        String invalid = call(factionContract, bearer(put("/api/faction/" + HOME + "/xp"), "admin")
                .contentType(MEDIA_TYPE).content("{\"balance\":-1}"), 422).getContentAsString();
        assertThat((List<String>) JsonPath.read(invalid, "$.violations[*].code")).containsExactly("violation.range");
        call(factionContract, bearer(put("/api/faction/" + HOME + "/xp"), "admin").contentType(MEDIA_TYPE)
                .content("{}"), 422);
        call(factionContract, get("/api/faction/unknown-faction/xp"), 404);
    }
}
