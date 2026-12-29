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
 * The faction resource against its authoritative OpenAPI contract (ADR-006, ADR-043): anonymous readers, players, and
 * the maintaining roles {@code ORGA} and {@code ADMIN}, with bearer tokens of the shared test decoder. Every faction a
 * test creates is deleted afterwards, because all test contexts share one database and other tests count the factions.
 */
class FactionsApiContractIT extends BearerTokenApiTestSupport {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "factions-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/faction";
    /** The id of the seed faction {@code delphi-council} in the synthetic test data. */
    private static final String SEED_ID = "d0489453-ced8-4a79-a6fd-dcdd5bbdb725";

    private static OpenApiContract contract;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;
    private String run;
    private String orga;
    private String admin;
    private String player;
    private final List<String> created = new ArrayList<>();

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
        orga = "orga" + run;
        admin = "admin" + run;
        player = "player" + run;
    }

    @AfterEach
    void deleteCreatedFactions() throws Exception {
        for (String slug : created) {
            int status = mvc.perform(bearer(delete(BASE + "/" + slug), orga, "orga")).andReturn().getResponse()
                    .getStatus();
            assertThat(status).as("cleanup of %s", slug).isIn(204, 404);
        }
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(
            final B request, final String user, final String group) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_" + group);
    }

    /** A token with the issuer of a realm: its first request creates the user profile of the user (ADR-056). */
    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B withIdentity(
            final B request, final String user, final String group) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_" + group + "_factions");
    }

    private static String body(final String slug, final String name) {
        return "{\"slug\":\"" + slug + "\",\"name\":\"" + name + "\",\"description\":\"Synthetic faction\","
                + "\"cosm\":\"aysle\",\"systemName\":\"Synthetic System\"}";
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

    /** Creates a faction as {@code ORGA} and remembers it for the cleanup. */
    private String create(final String slug) throws Exception {
        created.add(slug);
        MockHttpServletResponse response = call(bearer(post(BASE), orga, "orga").contentType(MEDIA_TYPE)
                .accept(MEDIA_TYPE).content(body(slug, "Faction " + run)), 201);
        assertThat(response.getHeader(HttpHeaders.LOCATION)).endsWith(BASE + "/" + slug);
        return JsonPath.read(response.getContentAsString(), "$.id");
    }

    private List<String> listedSlugs() throws Exception {
        return JsonPath.read(call(get(BASE).queryParam("size", "100").accept(MEDIA_TYPE), 200).getContentAsString(),
                "$.content[*].slug");
    }

    @Test
    void theSpecificationIsValid() {
        assertThat(contract.problems()).isEmpty();
    }

    @Test
    void anonymousCallersReadTheFactionsByIdAndBySlug() throws Exception {
        assertThat(listedSlugs()).containsSubsequence("delphi-council", "other-faction");

        String bySlug = call(get(BASE + "/delphi-council").accept(MEDIA_TYPE), 200).getContentAsString();
        String byId = call(get(BASE + "/" + SEED_ID).accept(MEDIA_TYPE), 200).getContentAsString();
        assertThat(byId).isEqualTo(bySlug);
        assertThat((String) JsonPath.read(bySlug, "$.id")).isEqualTo(SEED_ID);
        assertThat((String) JsonPath.read(bySlug, "$.name")).isEqualTo("Delphi Council");
        assertThat((String) JsonPath.read(bySlug, "$.description")).startsWith("The Delphi Council");
        assertThat((String) JsonPath.read(bySlug, "$.cosm")).isEqualTo("core-earth");
        assertThat((String) JsonPath.read(bySlug, "$.cosmId")).isEqualTo("f56ffdc1-8637-4ebb-835f-4a39e24f21da");
        assertThat(bySlug).doesNotContain("systemName");
        assertThat((String) JsonPath.read(call(get(BASE + "/other-faction"), 200).getContentAsString(), "$.cosm"))
                .isEqualTo("tharkold");

        MockHttpServletResponse german = call(get(BASE + "/delphi-council").header("Accept-Language", "de"), 200);
        assertThat(german.getHeader(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("de");
        assertThat((String) JsonPath.read(german.getContentAsString(), "$.name")).isEqualTo("Delphi-Rat");
        // Without a translation in the catalog, the stored name is the display name.
        assertThat((String) JsonPath.read(call(get(BASE + "/other-faction"), 200).getContentAsString(), "$.name"))
                .isEqualTo("Other Faction");

        call(get(BASE).queryParam("page", "-1"), 400);
    }

    @Test
    void orgaAndAdminCreateChangeAndDeleteFactions() throws Exception {
        String slug = "contract-" + run;
        String id = create(slug);
        assertThat(listedSlugs()).contains(slug);
        String createdBody = call(get(BASE + "/" + slug), 200).getContentAsString();
        assertThat((String) JsonPath.read(createdBody, "$.cosm")).isEqualTo("aysle");
        assertThat((String) JsonPath.read(createdBody, "$.cosmId")).isEqualTo("6cf031c3-ab0a-4d12-9173-91d74f7c809f");
        assertThat((String) JsonPath.read(createdBody, "$.systemName")).isEqualTo("Synthetic System");

        // A different slug in the body changes nothing: the slug is set at creation and never changes.
        String changed = call(bearer(put(BASE + "/" + id), orga, "orga").contentType(MEDIA_TYPE)
                .content("{\"slug\":\"moved-" + run + "\",\"cosm\":\"tharkold\",\"name\":\"Renamed " + run + "\","
                        + "\"historyEntry\":\"Renamed by the contract test\"}"), 200).getContentAsString();
        assertThat((String) JsonPath.read(changed, "$.slug")).isEqualTo(slug);
        assertThat((String) JsonPath.read(changed, "$.name")).isEqualTo("Renamed " + run);
        assertThat(changed).doesNotContain("\"description\"").doesNotContain("systemName");
        assertThat((String) JsonPath.read(changed, "$.cosm")).as("the cosm never changes").isEqualTo("aysle");
        call(get(BASE + "/moved-" + run), 404);

        String bySlug = call(bearer(put(BASE + "/" + slug), admin, "admin").contentType(MEDIA_TYPE)
                .content("{\"name\":\"Admin " + run + "\",\"description\":\"Changed by slug\"}"), 200)
                .getContentAsString();
        assertThat((String) JsonPath.read(bySlug, "$.id")).isEqualTo(id);
        assertThat((String) JsonPath.read(call(get(BASE + "/" + id), 200).getContentAsString(), "$.description"))
                .isEqualTo("Changed by slug");

        call(bearer(delete(BASE + "/" + slug), admin, "admin"), 204);

        // A deleted faction looks missing on every read and write, and its slug stays taken.
        call(get(BASE + "/" + slug), 404);
        call(get(BASE + "/" + id), 404);
        call(bearer(put(BASE + "/" + id), orga, "orga").contentType(MEDIA_TYPE).content(body(slug, "Ghost")), 404);
        call(bearer(put(BASE + "/" + slug), orga, "orga").contentType(MEDIA_TYPE).content(body(slug, "Ghost")), 404);
        call(bearer(delete(BASE + "/" + id), orga, "orga"), 404);
        call(bearer(delete(BASE + "/" + slug), orga, "orga"), 404);
        assertThat(listedSlugs()).doesNotContain(slug);
        call(bearer(post(BASE), orga, "orga").contentType(MEDIA_TYPE).content(body(slug, "Again")), 409);
    }

    @Test
    void aMissingCosmIsCoreEarth() throws Exception {
        String slug = "default-cosm-" + run;
        created.add(slug);
        String body = call(bearer(post(BASE), orga, "orga").contentType(MEDIA_TYPE)
                .content("{\"slug\":\"" + slug + "\",\"name\":\"Default cosm\"}"), 201).getContentAsString();

        assertThat((String) JsonPath.read(body, "$.cosm")).isEqualTo("core-earth");
        assertThat((String) JsonPath.read(body, "$.cosmId")).isEqualTo("f56ffdc1-8637-4ebb-835f-4a39e24f21da");
    }

    @Test
    void anUnknownCosmIsRejected() throws Exception {
        String slug = "cosmless-" + run;
        MockHttpServletResponse unknown = call(bearer(post(BASE), orga, "orga").contentType(MEDIA_TYPE)
                .content("{\"slug\":\"" + slug + "\",\"name\":\"Atlantis\",\"cosm\":\"atlantis\"}"), 400);
        assertThat(unknown.getContentAsString()).contains("violation.unknown-cosm");
        call(get(BASE + "/" + slug), 404);
    }

    @Test
    void aTakenSlugIsAConflict() throws Exception {
        MockHttpServletResponse response = call(bearer(post(BASE), orga, "orga").contentType(MEDIA_TYPE)
                .header("Accept-Language", "de").content(body("delphi-council", "Copy")), 409);

        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat((String) JsonPath.read(response.getContentAsString(), "$.title")).isEqualTo("Kürzel vergeben");
    }

    @Test
    void invalidSlugsAreRejectedAtCreation() throws Exception {
        List<String> invalid = List.of("a3f1c2d4-5e6f-4a7b-8c9d-0e1f2a3b4c5d", "x", "a" + "b".repeat(63), "A-b",
                "1abc", "-x");
        for (String slug : invalid) {
            created.add(slug);
            MockHttpServletResponse response = call(bearer(post(BASE), orga, "orga").contentType(MEDIA_TYPE)
                    .content(body(slug, "Invalid")), 400);
            assertThat((List<String>) JsonPath.read(response.getContentAsString(), "$.violations[*].field"))
                    .as(slug).containsExactly("slug");
            assertThat((List<String>) JsonPath.read(response.getContentAsString(), "$.violations[*].code"))
                    .as(slug).containsExactly("violation.pattern");
        }

        MockHttpServletResponse german = call(bearer(post(BASE), orga, "orga").contentType(MEDIA_TYPE)
                .header("Accept-Language", "de").content("{\"name\":\"\"}"), 400);
        assertThat((String) JsonPath.read(german.getContentAsString(), "$.title")).isEqualTo("Ungültige Fraktion");
        assertThat((List<String>) JsonPath.read(german.getContentAsString(), "$.violations[*].code"))
                .containsExactly("violation.required", "violation.required");
        call(bearer(post(BASE), orga, "orga").contentType(MEDIA_TYPE).content("{not json"), 400);
    }

    @Test
    void theReservedSlugIsRejectedAtCreationAndIsNoPath() throws Exception {
        created.add("new");
        MockHttpServletResponse response = call(bearer(post(BASE), orga, "orga").contentType(MEDIA_TYPE)
                .header("Accept-Language", "de").content(body("new", "Reserved")), 400);
        assertThat((String) JsonPath.read(response.getContentAsString(), "$.title")).isEqualTo("Ungültige Fraktion");
        assertThat((List<String>) JsonPath.read(response.getContentAsString(), "$.violations[*].field"))
                .containsExactly("slug");
        assertThat((List<String>) JsonPath.read(response.getContentAsString(), "$.violations[*].code"))
                .containsExactly("violation.reserved");
        assertThat((List<String>) JsonPath.read(response.getContentAsString(), "$.violations[*].message"))
                .containsExactly("Kürzel darf nicht new sein, weil new reserviert ist.");
        assertThat(listedSlugs()).doesNotContain("new");

        // /api/faction/new is neither a UUID nor a slug, so it reaches no faction.
        assertThat(mvc.perform(get(BASE + "/new")).andReturn().getResponse().getStatus()).isEqualTo(404);
        assertThat(mvc.perform(bearer(put(BASE + "/new"), orga, "orga").contentType(MEDIA_TYPE)
                .content(body("new", "Reserved"))).andReturn().getResponse().getStatus()).isEqualTo(404);
        assertThat(mvc.perform(bearer(delete(BASE + "/new"), orga, "orga")).andReturn().getResponse().getStatus())
                .isEqualTo(404);
    }

    @Test
    void aFactionWithActiveOperativesCannotBeDeleted() throws Exception {
        String slug = "busy-" + run;
        String id = create(slug);
        // The player owns the operative by the user profile, so the token carries an identity (ADR-056).
        MockHttpServletResponse operative = mvc.perform(withIdentity(post("/api/operative"), player, "player")
                .queryParam("faction", slug).contentType(MEDIA_TYPE)
                .content("{\"name\":\"Op-" + run + "\",\"cosm\":\"core-earth\"}")).andReturn().getResponse();
        assertThat(operative.getStatus()).as(operative.getContentAsString()).isEqualTo(201);
        String operativeId = JsonPath.read(operative.getContentAsString(), "$.id");

        call(bearer(delete(BASE + "/" + slug), orga, "orga"), 409);
        call(bearer(delete(BASE + "/" + id), admin, "admin"), 409);
        call(get(BASE + "/" + slug), 200);
        assertThat(listedSlugs()).contains(slug);

        // A retired operative is no longer active, so the faction can be deleted.
        assertThat(mvc.perform(withIdentity(post("/api/operative/" + operativeId + "/retirement"), player, "player"))
                .andReturn().getResponse().getStatus()).isEqualTo(200);
        call(bearer(delete(BASE + "/" + id), orga, "orga"), 204);
    }

    @Test
    void otherRolesAndAnonymousCallersMayNotChangeFactions() throws Exception {
        String seed = BASE + "/delphi-council";
        String seedById = BASE + "/" + SEED_ID;

        for (String group : List.of("player", "handler", "judge", "gm")) {
            String user = group + run;
            call(bearer(post(BASE), user, group).contentType(MEDIA_TYPE).content(body("denied-" + run, "Denied")),
                    403);
            call(bearer(put(seed), user, group).contentType(MEDIA_TYPE).content(body("delphi-council", "Denied")),
                    403);
            call(bearer(put(seedById), user, group).contentType(MEDIA_TYPE).content(body("x", "Denied")), 403);
            call(bearer(delete(seed), user, group), 403);
            call(bearer(delete(seedById), user, group), 403);
        }
        call(post(BASE).contentType(MEDIA_TYPE).content(body("denied-" + run, "Denied")), 401);
        call(put(seed).contentType(MEDIA_TYPE).content(body("delphi-council", "Denied")), 401);
        call(delete(seedById), 401);
        call(post(BASE).header(HttpHeaders.AUTHORIZATION, "Bearer garbage").contentType(MEDIA_TYPE)
                .content(body("denied-" + run, "Denied")), 401);

        assertThat(listedSlugs()).doesNotContain("denied-" + run);
        assertThat((String) JsonPath.read(call(get(seed), 200).getContentAsString(), "$.name"))
                .isEqualTo("Delphi Council");
    }

    @Test
    void theWritingOperationsAreDeprecatedAlsoInTheirErrorsAndReadingIsNot() throws Exception {
        String slug = "syn-deprecated-" + run;
        created.add(slug);

        for (RequestBuilder write : List.of(
                bearer(post(BASE), orga, "orga").contentType(MediaType.APPLICATION_JSON).content(body(slug, "SYN")),
                bearer(put(BASE + "/" + slug), orga, "orga").contentType(MediaType.APPLICATION_JSON)
                        .content(body(slug, " ")),
                bearer(delete(BASE + "/" + slug + "/images/logo"), orga, "orga"),
                bearer(delete(BASE + "/" + slug), orga, "orga"))) {
            MockHttpServletResponse response = mvc.perform(write).andReturn().getResponse();
            assertThat(response.getHeader("Deprecation")).isEqualTo("@1798502400");
            assertThat(response.getHeader("Sunset")).isEqualTo("Sat, 31 Jul 2027 00:00:00 GMT");
        }
        for (RequestBuilder other : List.of(get(BASE), get(BASE + "/delphi-council"), get(BASE + "/delphi-council/xp"),
                bearer(put(BASE + "/no-such-faction/xp"), orga, "orga").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"balance\":1}"))) {
            assertThat(mvc.perform(other).andReturn().getResponse().getHeader("Deprecation")).isNull();
        }
    }
}
