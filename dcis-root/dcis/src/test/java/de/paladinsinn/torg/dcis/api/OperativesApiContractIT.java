/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The operatives REST API against its authoritative OpenAPI contract (ADR-006, ADR-043): anonymous readers, players
 * (owner and others) and ORGA, bearer tokens validated by a test decoder, two factions.
 */
@SpringBootTest(properties = "dcis.catalog.factions=delphi-council,other-faction")
@Import({TestcontainersConfiguration.class, OperativesApiContractIT.Tokens.class})
class OperativesApiContractIT {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "operatives-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/factions/delphi-council/operatives";
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGP4z8DwHwAFAAH/iZk9HQAAAABJRU5ErkJggg==");

    private static OpenApiContract contract;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;
    private String alice;
    private String bob;
    private String orga;

    /** Bearer tokens have the form {@code <user>_<group>}; the decoder validates them without an identity provider. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Tokens {
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                String[] parts = token.split("_");
                if (parts.length != 2) {
                    throw new BadJwtException("not a test token");
                }
                return Jwt.withTokenValue(token).header("alg", "none").subject("sub-" + parts[0])
                        .claim("preferred_username", parts[0]).claim("groups", List.of(parts[1])).build();
            };
        }
    }

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String run = UUID.randomUUID().toString().substring(0, 8);
        alice = "alice" + run;
        bob = "bob" + run;
        orga = "orga" + run;
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(
            final B request, final String user, final String group) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_" + group);
    }

    private static String body(final String name) {
        return "{\"name\":\"" + name + "\",\"cosm\":\"core-earth\",\"occupation\":\"Realm Runner\","
                + "\"description\":\"Experienced field operator\"}";
    }

    private static String uniqueName() {
        return "Op-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Performs the request, checks the status and validates the response against the contract. */
    private MockHttpServletResponse call(final RequestBuilder request, final int status)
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
        List<String> violations = contract.validateResponse(path, result.getRequest().getMethod(), builder.build());
        assertThat(violations).as("contract violations of %s %s", path, response.getContentAsString()).isEmpty();
        return response;
    }

    private String create(final String user, final String name) throws Exception {
        MockHttpServletResponse response = call(bearer(post(BASE), user, "player")
                .contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(body(name)), 201);
        assertThat(response.getHeader(HttpHeaders.LOCATION)).endsWith(BASE + "/" + JsonPath.read(
                response.getContentAsString(), "$.id"));
        return JsonPath.read(response.getContentAsString(), "$.id");
    }

    @Test
    void theSpecificationIsValid() {
        assertThat(contract.problems()).isEmpty();
    }

    @Test
    void factionsAndCosmsArePublicAndLocalized() throws Exception {
        MockHttpServletResponse factions = call(get("/api/factions").accept(MEDIA_TYPE), 200);
        assertThat((List<String>) JsonPath.read(factions.getContentAsString(), "$[*].slug"))
                .containsExactly("delphi-council", "other-faction");
        assertThat((String) JsonPath.read(factions.getContentAsString(), "$[0].name")).isEqualTo("Delphi Council");
        assertThat((String) JsonPath.read(factions.getContentAsString(), "$[1].name")).isEqualTo("Other Faction");

        MockHttpServletResponse cosms = call(get("/api/cosms").accept(MEDIA_TYPE).header("Accept-Language", "de"), 200);
        assertThat(cosms.getHeader(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("de");
        assertThat((List<String>) JsonPath.read(cosms.getContentAsString(), "$[*].slug")).hasSize(19);
        assertThat((String) JsonPath.read(cosms.getContentAsString(), "$[0].name")).isEqualTo("Kernerde");
    }

    @Test
    void playersRegisterReadAndFilterOperatives() throws Exception {
        String name = uniqueName();
        String id = create(alice, name);

        MockHttpServletResponse list = call(get(BASE).accept(MEDIA_TYPE).queryParam("q", name), 200);
        assertThat((List<String>) JsonPath.read(list.getContentAsString(), "$.content[*].id")).containsExactly(id);
        assertThat((Integer) JsonPath.read(list.getContentAsString(), "$.totalElements")).isEqualTo(1);
        assertThat((String) JsonPath.read(list.getContentAsString(), "$.content[0].clearance.level"))
                .isEqualTo("alpha");

        call(get(BASE).queryParam("q", name).queryParam("cosm", "tharkold"), 200);
        assertThat((Integer) JsonPath.read(call(get(BASE).queryParam("q", name).queryParam("cosm", "tharkold"), 200)
                .getContentAsString(), "$.totalElements")).isZero();
        assertThat((Integer) JsonPath.read(call(get(BASE).queryParam("q", name).queryParam("clearance", "beta"), 200)
                .getContentAsString(), "$.totalElements")).isZero();
        assertThat((Integer) JsonPath.read(call(get(BASE).queryParam("q", name).queryParam("clearance", "alpha"), 200)
                .getContentAsString(), "$.totalElements")).isEqualTo(1);
        call(get(BASE).queryParam("page", "3").queryParam("size", "1"), 200);
        call(get(BASE).queryParam("clearance", " "), 200);
    }

    @Test
    void ownerAndNotesAreOnlyVisibleToThoseWhoMaySeeThem() throws Exception {
        String id = create(alice, uniqueName());
        String url = BASE + "/" + id;
        call(bearer(put(url), orga, "orga").contentType(MEDIA_TYPE).content(
                "{\"name\":\"Renamed-" + id.substring(0, 4) + "\",\"xp\":60,\"notes\":\"internal\"}"), 200);

        String anonymous = call(get(url).accept(MEDIA_TYPE), 200).getContentAsString();
        String owner = call(bearer(get(url), alice, "player").accept(MEDIA_TYPE), 200).getContentAsString();
        String other = call(bearer(get(url), bob, "player"), 200).getContentAsString();
        String privileged = call(bearer(get(url), orga, "orga"), 200).getContentAsString();

        assertThat(anonymous).doesNotContain("\"owner\"").doesNotContain("\"notes\"");
        assertThat(other).doesNotContain("\"owner\"").doesNotContain("\"notes\"");
        assertThat(owner).contains("\"owner\":\"" + alice + "\"").doesNotContain("\"notes\"");
        assertThat(privileged).contains("\"owner\":\"" + alice + "\"").contains("\"notes\":\"internal\"");
        for (String json : List.of(anonymous, owner, other, privileged)) {
            assertThat(json).doesNotContain("money").doesNotContain("faction");
            assertThat((Integer) JsonPath.read(json, "$.xp")).isEqualTo(60);
            assertThat((String) JsonPath.read(json, "$.clearance.level")).isEqualTo("beta");
        }
    }

    @Test
    void playersChangeTheirProfileButNotXpAndNotes() throws Exception {
        String id = create(alice, uniqueName());
        String url = BASE + "/" + id;

        String updated = call(bearer(put(url), alice, "player").contentType(MEDIA_TYPE).content(
                "{\"name\":\"Updated-" + id.substring(0, 6) + "\",\"cosm\":\"tharkold\",\"occupation\":\"Pilot\","
                        + "\"portraitUrl\":\"https://example.org/a.png\",\"xp\":900,\"notes\":\"mine\"}"), 200)
                .getContentAsString();

        assertThat((String) JsonPath.read(updated, "$.cosm.slug")).isEqualTo("tharkold");
        assertThat((String) JsonPath.read(updated, "$.occupation")).isEqualTo("Pilot");
        assertThat((String) JsonPath.read(updated, "$.portraitUrl")).isEqualTo("https://example.org/a.png");
        assertThat((Integer) JsonPath.read(updated, "$.xp")).isZero();
        assertThat(updated).doesNotContain("\"notes\"");
    }

    @Test
    void otherPlayersAndAnonymousUsersMayNotChangeOperatives() throws Exception {
        String id = create(alice, uniqueName());
        String url = BASE + "/" + id;

        call(bearer(put(url), bob, "player").contentType(MEDIA_TYPE).content(body("Hijacked")), 403);
        call(bearer(post(url + "/retirement"), bob, "player"), 403);
        call(bearer(delete(url), bob, "player"), 403);
        call(put(url).contentType(MEDIA_TYPE).content(body("Hijacked")), 401);
        call(post(BASE).contentType(MEDIA_TYPE).content(body("Anonymous")), 401);
        call(post(url + "/retirement"), 401);
        call(delete(url), 401);
        call(post(BASE).header(HttpHeaders.AUTHORIZATION, "Bearer garbage").contentType(MEDIA_TYPE)
                .content(body("Garbage")), 401);
    }

    @Test
    void unknownIdsAndFactionsAreNotFound() throws Exception {
        String unknown = BASE + "/" + UUID.randomUUID();

        call(get(unknown), 404);
        // Saving an unknown id would create an operative, so the target is checked first.
        call(bearer(put(unknown), alice, "player").contentType(MEDIA_TYPE).content(body("Ghost-Writer")), 404);
        call(bearer(post(unknown + "/retirement"), alice, "player"), 404);
        call(bearer(delete(unknown), alice, "player"), 404);
        call(get("/api/factions/nobody/operatives"), 404);
        call(get("/api/factions/nobody/operatives/" + UUID.randomUUID()), 404);
        call(bearer(post("/api/factions/nobody/operatives"), alice, "player").contentType(MEDIA_TYPE)
                .content(body("Nowhere")), 404);
        call(bearer(put("/api/factions/nobody/operatives/" + UUID.randomUUID()), alice, "player")
                .contentType(MEDIA_TYPE).content(body("Nowhere")), 404);
        call(bearer(post("/api/factions/nobody/operatives/" + UUID.randomUUID() + "/retirement"), alice, "player"),
                404);
        call(bearer(delete("/api/factions/nobody/operatives/" + UUID.randomUUID()), alice, "player"), 404);
    }

    @Test
    void anOperativeOfAnotherFactionLooksMissing() throws Exception {
        MockHttpServletResponse created = call(bearer(post("/api/factions/other-faction/operatives"), alice, "player")
                .contentType(MEDIA_TYPE).content(body(uniqueName())), 201);
        String id = JsonPath.read(created.getContentAsString(), "$.id");

        call(get("/api/factions/other-faction/operatives/" + id), 200);
        call(get(BASE + "/" + id), 404);
        call(bearer(put(BASE + "/" + id), alice, "player").contentType(MEDIA_TYPE).content(body("Moved-Away")), 404);
        call(bearer(post(BASE + "/" + id + "/retirement"), alice, "player"), 404);
        call(bearer(delete(BASE + "/" + id), alice, "player"), 404);
    }

    @Test
    void theIdIsNeverChosenByTheClient() throws Exception {
        UUID wanted = UUID.randomUUID();

        MockHttpServletResponse response = call(bearer(post(BASE), alice, "player").contentType(MEDIA_TYPE)
                .content("{\"id\":\"" + wanted + "\"," + body(uniqueName()).substring(1)), 201);

        assertThat((String) JsonPath.read(response.getContentAsString(), "$.id")).isNotEqualTo(wanted.toString());
    }

    @Test
    void ruleViolationsAreReportedAsLocalizedProblemDetails() throws Exception {
        MockHttpServletResponse german = call(bearer(post(BASE), alice, "player").contentType(MEDIA_TYPE)
                .header("Accept-Language", "de")
                .content("{\"name\":\"x\",\"cosm\":\"atlantis\"}"), 422);

        assertThat(german.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(german.getHeader(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("de");
        String json = german.getContentAsString();
        assertThat((String) JsonPath.read(json, "$.title")).isEqualTo("Ungültiger Operator");
        assertThat((List<String>) JsonPath.read(json, "$.violations[*].code"))
                .contains("violation.length", "violation.pattern", "violation.unknown-cosm");
        assertThat((List<String>) JsonPath.read(json, "$.violations[*].message"))
                .contains("Name muss zwischen 3 und 100 Zeichen lang sein.", "Kosmos ist kein bekannter Kosmos.");

        MockHttpServletResponse english = call(bearer(post(BASE), alice, "player").contentType(MEDIA_TYPE)
                .header("Accept-Language", "en-GB").content("{\"cosm\":\"core-earth\"}"), 422);
        assertThat((String) JsonPath.read(english.getContentAsString(), "$.violations[0].message"))
                .isEqualTo("Name is required.");
    }

    @Test
    void malformedInputIsABadRequest() throws Exception {
        call(get(BASE + "/not-a-uuid"), 400);
        call(get(BASE).queryParam("clearance", "supreme"), 400);
        call(get(BASE).queryParam("size", "0"), 400);
        call(get(BASE).queryParam("page", "-1"), 400);
        call(bearer(post(BASE), alice, "player").contentType(MEDIA_TYPE).content("{not json"), 400);
        MockHttpServletResponse german = call(get(BASE).queryParam("size", "0").header("Accept-Language", "de"), 400);
        assertThat((String) JsonPath.read(german.getContentAsString(), "$.title")).isEqualTo("Ungültige Anfrage");
    }

    @Test
    void retiredOperativesAreOnlyListedOnRequest() throws Exception {
        String name = uniqueName();
        String id = create(alice, name);

        String retired = call(bearer(post(BASE + "/" + id + "/retirement"), alice, "player"), 200)
                .getContentAsString();

        assertThat((Boolean) JsonPath.read(retired, "$.retired")).isTrue();
        assertThat(retired).contains("\"retiredAt\"");
        assertThat((Integer) JsonPath.read(call(get(BASE).queryParam("q", name), 200).getContentAsString(),
                "$.totalElements")).isZero();
        assertThat((Integer) JsonPath.read(call(get(BASE).queryParam("q", name).queryParam("includeRetired", "true"),
                200).getContentAsString(), "$.totalElements")).isEqualTo(1);
    }

    @Test
    void deletingPseudonymizesTheOperative() throws Exception {
        String id = create(alice, uniqueName());
        String url = BASE + "/" + id;

        call(bearer(delete(url), alice, "player"), 204);

        String privileged = call(bearer(get(url), orga, "orga"), 200).getContentAsString();
        assertThat((String) JsonPath.read(privileged, "$.name")).isEqualTo("pseudonym-" + id.replace("-", ""));
        assertThat((String) JsonPath.read(privileged, "$.owner")).isEqualTo("torganized-play");
        assertThat((Boolean) JsonPath.read(privileged, "$.retired")).isTrue();
        assertThat(privileged).doesNotContain("\"description\"").doesNotContain("\"portraitUrl\"");
        // the former owner has no access any more
        call(bearer(put(url), alice, "player").contentType(MEDIA_TYPE).content(body("Back-Again")), 403);
    }

    @Test
    void uploadedPortraitsArePrefixedWithTheContextPath() throws Exception {
        String portrait = "/images/" + UUID.randomUUID();
        MockHttpServletResponse created = mvc.perform(bearer(post("/operatives" + BASE), alice, "player")
                .contextPath("/operatives").contentType(MEDIA_TYPE)
                .content(body(uniqueName()).replace("}", ",\"portraitUrl\":\"" + portrait + "\"}"))).andReturn()
                .getResponse();
        assertThat(created.getStatus()).isEqualTo(201);
        String id = JsonPath.read(created.getContentAsString(), "$.id");
        assertThat((String) JsonPath.read(created.getContentAsString(), "$.portraitUrl"))
                .isEqualTo("/operatives" + portrait);

        // the form a client sends back (with the context path) is accepted again
        MockHttpServletResponse updated = mvc.perform(bearer(put("/operatives" + BASE + "/" + id), alice, "player")
                .contextPath("/operatives").contentType(MEDIA_TYPE)
                .content(body("Round-Trip").replace("}", ",\"portraitUrl\":\"/operatives" + portrait + "\"}")))
                .andReturn().getResponse();
        assertThat(updated.getStatus()).isEqualTo(200);
        assertThat((String) JsonPath.read(updated.getContentAsString(), "$.portraitUrl"))
                .isEqualTo("/operatives" + portrait);
    }

    @Test
    void imagesAreUploadedWithATokenServedPubliclyAndRemovedWithTheirPortrait() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "portrait.png", "image/png", PNG);
        call(multipart("/api/images").file(file), 401);
        call(bearer(multipart("/api/images").file(new MockMultipartFile("file", "x.png", "image/png",
                "not an image".getBytes(StandardCharsets.UTF_8))), alice, "player"), 400);

        MockHttpServletResponse uploaded = call(bearer(multipart("/api/images").file(file), alice, "player"), 201);
        String url = JsonPath.read(uploaded.getContentAsString(), "$.url");
        assertThat(mvc.perform(get(url)).andReturn().getResponse().getStatus()).isEqualTo(200);

        String id = JsonPath.read(call(bearer(post(BASE), alice, "player").contentType(MEDIA_TYPE).content(
                body(uniqueName()).replace("}", ",\"portraitUrl\":\"" + url + "\"}")), 201).getContentAsString(),
                "$.id");
        call(bearer(put(BASE + "/" + id), alice, "player").contentType(MEDIA_TYPE).content(
                body("Other-Portrait").replace("}", ",\"portraitUrl\":\"https://example.org/b.png\"}")), 200);

        assertThat(mvc.perform(get(url)).andReturn().getResponse().getStatus()).isEqualTo(404);
    }
}
