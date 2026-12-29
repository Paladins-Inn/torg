/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The mission resource against its authoritative OpenAPI contract (ADR-006, ADR-007, ADR-043): anonymous readers,
 * players, judges, and the roles {@code ORGA} and {@code ADMIN}, with bearer tokens of the shared test decoder. Only
 * {@code ORGA} and {@code ADMIN} create and delete missions (decision of 2026-12-24); the delete is a soft delete with
 * a UTC timestamp. All test contexts share one database: every mission a test creates is removed afterwards, together
 * with its factions and its history.
 */
class MissionsApiContractIT extends BearerTokenApiTestSupport {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "missions-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/mission";
    /** The published mission of the synthetic test data, assigned to two factions. */
    private static final String SEED_ID = "30000000-0000-4000-8000-000000000001";
    private static final String HOME = "delphi-council";
    private static final String OTHER = "other-faction";
    /** An ISO 8601 timestamp in UTC with seconds and the suffix {@code Z}. */
    private static final String UTC = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";

    private static OpenApiContract contract;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private String run;
    private final List<UUID> created = new ArrayList<>();

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void removeCreatedMissions() {
        for (UUID id : created) {
            jdbc.update("delete from history_entry where owner_id = ?", id);
            jdbc.update("delete from dcis_mission_faction where mission_id = ?", id);
            jdbc.update("delete from dcis_mission where id = ?", id);
        }
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(
            final B request, final String role) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + role + "_" + role);
    }

    private static String body(final String name, final String extra) {
        return "{\"name\":\"" + name + "\",\"description\":\"Invented mission for the API test.\","
                + "\"start\":\"2027-01-15T19:00:00+01:00\",\"period\":\"P2M\",\"successCriteria\":\"One\","
                + "\"goodSuccessCriteria\":\"Two\",\"outstandingSuccessCriteria\":\"Three\"" + extra + "}";
    }

    /** Performs the request, checks the status and validates the response against the contract. */
    private MockHttpServletResponse call(final RequestBuilder request, final int status) throws Exception {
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
        List<String> violations = contract.validateResponse(path, result.getRequest().getMethod(), builder.build());
        assertThat(violations).as("contract violations of %s %s", path, response.getContentAsString()).isEmpty();
        return response;
    }

    /** Creates a mission as the role and remembers it for the cleanup. */
    private String create(final String role, final String name, final String extra) throws Exception {
        MockHttpServletResponse response = call(bearer(post(BASE), role).contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content(body(name, extra)), 201);
        String id = JsonPath.read(response.getContentAsString(), "$.id");
        created.add(UUID.fromString(id));
        assertThat(response.getHeader(HttpHeaders.LOCATION)).endsWith(BASE + "/" + id);
        return id;
    }

    private List<String> listedNames(final String role, final String faction, final boolean includeDeleted)
            throws Exception {
        var request = get(BASE).queryParam("faction", faction).queryParam("q", run)
                .queryParam("includeDeleted", String.valueOf(includeDeleted)).queryParam("size", "100");
        return JsonPath.read(call(role == null ? request : bearer(request, role), 200).getContentAsString(),
                "$.content[*].name");
    }

    @Test
    void theSpecificationIsValid() {
        assertThat(contract.problems()).isEmpty();
    }

    @Test
    void anonymousCallersReadPublishedMissions() throws Exception {
        String list = call(get(BASE).accept(MEDIA_TYPE).queryParam("size", "100"), 200).getContentAsString();
        assertThat((List<String>) JsonPath.read(list, "$.content[*].id")).contains(SEED_ID);

        String detail = call(get(BASE + "/" + SEED_ID).accept(MEDIA_TYPE), 200).getContentAsString();
        assertThat((String) JsonPath.read(detail, "$.name")).isEqualTo("SYN Mission");
        assertThat((Boolean) JsonPath.read(detail, "$.published")).isTrue();
        assertThat((List<String>) JsonPath.read(detail, "$.factions")).contains(HOME);
        assertThat((String) JsonPath.read(detail, "$.start")).as("UTC with seconds").isEqualTo("2026-01-01T00:00:00Z");
        assertThat((String) JsonPath.read(detail, "$.period")).isEqualTo("P3M");
        assertThat((String) JsonPath.read(detail, "$.created")).matches(UTC);
        assertThat((String) JsonPath.read(detail, "$.modified")).matches(UTC);

        call(get(BASE + "/" + SEED_ID).queryParam("faction", "unknown-faction"), 404);
        call(get(BASE).queryParam("faction", "unknown-faction"), 404);
        call(get(BASE + "/30000000-0000-4000-8000-0000000000ff"), 404);
        // Only an id of the shape of a UUID is a public read, so an anonymous caller would get 401.
        call(bearer(get(BASE + "/not-a-uuid"), "player"), 400);
        call(get(BASE).queryParam("page", "-1"), 400);
        call(get(BASE).queryParam("includeDeleted", "true"), 403);
        call(bearer(get(BASE).queryParam("includeDeleted", "true"), "player"), 403);
    }

    @Test
    void orgaCreatesChangesDeletesAndRestoresAMission() throws Exception {
        String name = "API Mission " + run;
        String id = create("orga", name, ",\"factions\":[\"" + HOME + "\"],\"published\":false");

        // Unpublished: only the managers see it.
        call(get(BASE + "/" + id), 404);
        assertThat(listedNames(null, HOME, false)).doesNotContain(name);
        String detail = call(bearer(get(BASE + "/" + id), "judge"), 200).getContentAsString();
        assertThat((Integer) JsonPath.read(detail, "$.version")).isNotNull();
        assertThat((String) JsonPath.read(detail, "$.start")).isEqualTo("2027-01-15T18:00:00Z");
        assertThat((String) JsonPath.read(detail, "$.end")).isEqualTo("2027-03-15T18:00:00Z");
        assertThat((String) JsonPath.read(detail, "$.period")).isEqualTo("P2M");
        assertThat((List<String>) JsonPath.read(detail, "$.factions")).containsExactly(HOME);
        int version = JsonPath.read(detail, "$.version");

        // The judge changes it, assigns a second faction, and publishes it.
        String changed = call(bearer(put(BASE + "/" + id), "judge").contentType(MEDIA_TYPE)
                .content(body(name, ",\"version\":" + version + ",\"published\":true,\"factions\":[\"" + HOME
                        + "\",\"" + OTHER + "\"],\"period\":\"P3M\",\"historyEntry\":\"Published by the test\"")),
                200).getContentAsString();
        assertThat((List<String>) JsonPath.read(changed, "$.factions")).containsExactly(HOME, OTHER);
        assertThat((String) JsonPath.read(changed, "$.period")).isEqualTo("P3M");
        assertThat(listedNames(null, OTHER, false)).contains(name);

        // The version that was read is outdated now.
        call(bearer(put(BASE + "/" + id), "orga").contentType(MEDIA_TYPE)
                .content(body(name, ",\"version\":" + version)), 409);

        // The judge does not delete it; the orga does, with a timestamp in UTC.
        call(bearer(delete(BASE + "/" + id), "judge"), 403);
        call(get(BASE + "/" + id), 200);
        call(bearer(delete(BASE + "/" + id).queryParam("faction", OTHER), "orga"), 204);

        call(get(BASE + "/" + id), 404);
        call(bearer(get(BASE + "/" + id), "orga"), 404);
        call(bearer(get(BASE + "/" + id).queryParam("includeDeleted", "true"), "player"), 403);
        String deleted = call(bearer(get(BASE + "/" + id).queryParam("includeDeleted", "true"), "judge"), 200)
                .getContentAsString();
        assertThat((Boolean) JsonPath.read(deleted, "$.deleted")).isTrue();
        assertThat((String) JsonPath.read(deleted, "$.deletedAt")).matches(UTC);
        assertThat(listedNames(null, HOME, false)).doesNotContain(name);
        assertThat(listedNames("orga", HOME, true)).contains(name);
        assertThat(jdbc.queryForList("select data from history_entry where owner_id = ? order by created",
                String.class, UUID.fromString(id))).contains("Created mission", "Published by the test",
                "Deleted mission");

        // A deleted mission is neither changed nor deleted again; the delete answers 204 without a change.
        call(bearer(put(BASE + "/" + id), "orga").contentType(MEDIA_TYPE).content(body(name, "")), 404);
        call(bearer(delete(BASE + "/" + id), "admin"), 204);
        assertThat(jdbc.queryForObject("select count(*) from history_entry where owner_id = ? and data = ?",
                Integer.class, UUID.fromString(id), "Deleted mission")).isEqualTo(1);

        // Restoring: not for players, but for the judge.
        call(bearer(post(BASE + "/" + id + "/restore"), "player"), 403);
        String restored = call(bearer(post(BASE + "/" + id + "/restore"), "judge"), 200).getContentAsString();
        assertThat((Boolean) JsonPath.read(restored, "$.deleted")).isFalse();
        assertThat(restored).doesNotContain("deletedAt");
        call(get(BASE + "/" + id), 200);
        call(bearer(post(BASE + "/30000000-0000-4000-8000-0000000000fe/restore"), "admin"), 404);
    }

    @Test
    void adminDeletesAndTheFactionOfTheRequestApplies() throws Exception {
        String name = "Admin Mission " + run;
        // Without factions in the body, the faction of the request applies.
        String id = JsonPath.read(call(bearer(post(BASE).queryParam("faction", OTHER), "admin")
                .contentType(MEDIA_TYPE).content(body(name, ",\"published\":true")), 201).getContentAsString(), "$.id");
        created.add(UUID.fromString(id));

        assertThat((List<String>) JsonPath.read(call(get(BASE + "/" + id), 200).getContentAsString(), "$.factions"))
                .containsExactly(OTHER);
        call(get(BASE + "/" + id).queryParam("faction", HOME), 404);
        call(bearer(delete(BASE + "/" + id).queryParam("faction", HOME), "admin"), 204);
        call(get(BASE + "/" + id), 200);

        call(bearer(delete(BASE + "/" + id), "admin"), 204);
        call(get(BASE + "/" + id), 404);
    }

    @Test
    void invalidMissionsAreUnprocessable() throws Exception {
        MockHttpServletResponse german = call(bearer(post(BASE), "orga").contentType(MEDIA_TYPE)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "de").content("{\"name\":\"\",\"factions\":[]}"), 422);
        assertThat(german.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat((String) JsonPath.read(german.getContentAsString(), "$.title")).isEqualTo("Ungültige Mission");
        assertThat((List<String>) JsonPath.read(german.getContentAsString(), "$.violations[*].field"))
                .contains("name", "description", "factions");

        MockHttpServletResponse period = call(bearer(post(BASE), "orga").contentType(MEDIA_TYPE)
                .content(body("Bad period " + run, ",\"period\":\"soon\"")), 422);
        assertThat((List<String>) JsonPath.read(period.getContentAsString(), "$.violations[*].code"))
                .containsExactly("violation.period");
        call(bearer(post(BASE), "orga").contentType(MEDIA_TYPE)
                .content(body("Unknown faction " + run, ",\"factions\":[\"unknown-faction\"]")), 422);
        call(bearer(post(BASE), "orga").contentType(MEDIA_TYPE).content("{not json"), 400);
        assertThat(listedNames("orga", HOME, false)).isEmpty();
    }

    @Test
    void otherRolesAndAnonymousCallersMayNotChangeMissions() throws Exception {
        for (String role : List.of("player", "handler", "commander", "judge")) {
            call(bearer(post(BASE), role).contentType(MEDIA_TYPE).content(body("Denied " + run, "")), 403);
            call(bearer(delete(BASE + "/" + SEED_ID), role), 403);
        }
        for (String role : List.of("player", "handler", "commander")) {
            call(bearer(put(BASE + "/" + SEED_ID), role).contentType(MEDIA_TYPE).content(body("Denied", "")), 403);
            call(bearer(post(BASE + "/" + SEED_ID + "/restore"), role), 403);
        }
        call(post(BASE).contentType(MEDIA_TYPE).content(body("Denied " + run, "")), 401);
        call(put(BASE + "/" + SEED_ID).contentType(MEDIA_TYPE).content(body("Denied", "")), 401);
        call(delete(BASE + "/" + SEED_ID), 401);
        call(post(BASE + "/" + SEED_ID + "/restore"), 401);

        assertThat(listedNames("orga", HOME, true)).isEmpty();
        assertThat((String) JsonPath.read(call(get(BASE + "/" + SEED_ID), 200).getContentAsString(), "$.name"))
                .isEqualTo("SYN Mission");
    }

    /** The CED is optional (ADR-062): that of the campaign for a new mission, the stored one for a change. */
    @Test
    void theCoreEarthDateIsOptional() throws Exception {
        String preset = create("orga", "API Mission preset " + run, ",\"factions\":[\"" + HOME + "\"],\"published\":true");
        String own = create("orga", "API Mission own " + run,
                ",\"factions\":[\"" + HOME + "\"],\"published\":true,\"ced\":\"2018-03-31\"");

        assertThat(ced(preset)).isEqualTo("2017-04-02");
        assertThat(ced(own)).isEqualTo("2018-03-31");
        call(bearer(put(BASE + "/" + own), "orga").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content(body("API Mission own " + run, "")), 200);
        assertThat(ced(own)).isEqualTo("2018-03-31");
    }

    private String ced(final String id) throws Exception {
        return JsonPath.read(call(get(BASE + "/" + id).accept(MEDIA_TYPE), 200).getContentAsString(), "$.ced");
    }
}
