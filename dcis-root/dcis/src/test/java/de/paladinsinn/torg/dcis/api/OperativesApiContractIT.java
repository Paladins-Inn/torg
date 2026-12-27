/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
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
 * (owner and others) and ORGA, bearer tokens validated by a test decoder, two factions named by the query parameter
 * {@code faction} or by the stored operative. All tokens carry the issuer of the realm {@value #REALM}, so the first
 * request of a user creates the user profile, whose id decides the ownership (ADR-056).
 */
class OperativesApiContractIT extends BearerTokenApiTestSupport {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "operatives-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/operative";
    private static final String REALM = "operatives";
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGP4z8DwHwAFAAH/iZk9HQAAAABJRU5ErkJggg==");

    private static OpenApiContract contract;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private HistoryPersistencePort historyEntries;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private String alice;
    private String bob;
    private String orga;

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
        return request.header(HttpHeaders.AUTHORIZATION, auth(user + "_" + group));
    }

    /** The header value of a token {@code <user>_<group>} with the issuer of the realm of this test. */
    private static String auth(final String token) {
        return "Bearer " + token + "_" + REALM;
    }

    /** The id of the user profile that the first request of the user created (ADR-056). */
    private String profileId(final String user) {
        return jdbc.queryForObject("select id from torg_user_profile where issuer = ? and subject = ?", UUID.class,
                ISSUER_PREFIX + REALM, "sub-" + user).toString();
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
                .containsExactly("delphi-council", "other-faction", "synthetic-faction");
        assertThat((String) JsonPath.read(factions.getContentAsString(), "$[0].name")).isEqualTo("Delphi Council");
        assertThat((String) JsonPath.read(factions.getContentAsString(), "$[1].name")).isEqualTo("Other Faction");
        assertThat((String) JsonPath.read(factions.getContentAsString(), "$[2].name")).isEqualTo("Synthetic Faction");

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
        assertThat(anonymous).doesNotContain("\"ownerName\"");
        assertThat(other).doesNotContain("\"ownerName\"");
        // The owner is the user profile of alice, named by its id and its name (ADR-056).
        String aliceProfile = profileId(alice);
        assertThat(owner).contains("\"owner\":\"" + aliceProfile + "\"").contains("\"ownerName\":\"" + alice + "\"")
                .doesNotContain("\"notes\"");
        assertThat(privileged).contains("\"owner\":\"" + aliceProfile + "\"")
                .contains("\"ownerName\":\"" + alice + "\"").contains("\"notes\":\"internal\"");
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
        call(get(BASE).queryParam("faction", "nobody"), 404);
        call(get(BASE + "/" + UUID.randomUUID()).queryParam("faction", "nobody"), 404);
        call(bearer(post(BASE), alice, "player").queryParam("faction", "nobody").contentType(MEDIA_TYPE)
                .content(body("Nowhere")), 404);
        call(bearer(put(BASE + "/" + UUID.randomUUID()), alice, "player").queryParam("faction", "nobody")
                .contentType(MEDIA_TYPE).content(body("Nowhere")), 404);
        call(bearer(post(BASE + "/" + UUID.randomUUID() + "/retirement"), alice, "player")
                .queryParam("faction", "nobody"), 404);
        call(bearer(delete(BASE + "/" + UUID.randomUUID()), alice, "player").queryParam("faction", "nobody"), 404);
    }

    @Test
    void anOperativeOfAnotherFactionLooksMissing() throws Exception {
        MockHttpServletResponse created = call(bearer(post(BASE), alice, "player")
                .queryParam("faction", "other-faction").contentType(MEDIA_TYPE).content(body(uniqueName())), 201);
        String id = JsonPath.read(created.getContentAsString(), "$.id");

        call(get(BASE + "/" + id).queryParam("faction", "other-faction"), 200);
        call(get(BASE + "/" + id).queryParam("faction", "delphi-council"), 404);
        call(bearer(put(BASE + "/" + id), alice, "player").queryParam("faction", "delphi-council")
                .contentType(MEDIA_TYPE).content(body("Moved-Away")), 404);
        call(bearer(post(BASE + "/" + id + "/retirement"), alice, "player").queryParam("faction", "delphi-council"),
                404);
        call(bearer(delete(BASE + "/" + id), alice, "player").queryParam("faction", "delphi-council"), 404);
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
        assertThat((String) JsonPath.read(json, "$.title")).isEqualTo("Ungültiger Agent");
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
    void aNameOfTheSameOwnerAnswers422ForCreateAndUpdateButNotForOtherOwnersOrTheOperativeItself() throws Exception {
        String name = uniqueName();
        String id = create(alice, name);

        MockHttpServletResponse duplicate = call(bearer(post(BASE), alice, "player").contentType(MEDIA_TYPE)
                .header("Accept-Language", "de").content(body(name)), 422);
        assertThat(duplicate.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat((String) JsonPath.read(duplicate.getContentAsString(), "$.violations[0].field")).isEqualTo("name");
        assertThat((String) JsonPath.read(duplicate.getContentAsString(), "$.violations[0].code"))
                .isEqualTo("violation.name-taken");
        assertThat((String) JsonPath.read(duplicate.getContentAsString(), "$.violations[0].message"))
                .isEqualTo("Name: Ein anderer Agent desselben Spielers hat bereits diesen Namen.");

        // The comparison is the one of the constraint: case sensitive.
        call(bearer(post(BASE), alice, "player").contentType(MEDIA_TYPE).content(body(name.toLowerCase())), 201);
        // Another owner may use the name.
        String bobs = create(bob, name);

        call(bearer(put(BASE + "/" + bobs), bob, "player").contentType(MEDIA_TYPE).content(body(name)), 200);
        String second = create(alice, uniqueName());
        MockHttpServletResponse rename = call(bearer(put(BASE + "/" + second), alice, "player")
                .contentType(MEDIA_TYPE).content(body(name)), 422);
        assertThat((List<String>) JsonPath.read(rename.getContentAsString(), "$.violations[*].code"))
                .containsExactly("violation.name-taken");
        assertThat(id).isNotEqualTo(second);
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
        assertThat((Integer) JsonPath.read(call(get(BASE).queryParam("q", name).queryParam("includeDeleted", "true"),
                200).getContentAsString(), "$.totalElements")).isEqualTo(1);
    }

    @Test
    void ownersJudgesAndAdminsReactivateARetiredOperative() throws Exception {
        String name = uniqueName();
        String id = create(alice, name);
        String url = BASE + "/" + id + "/retirement";
        call(bearer(post(url), alice, "player"), 200);

        MockHttpServletResponse reactivated = call(bearer(delete(url), alice, "player"), 204);

        assertThat(reactivated.getContentAsString()).isEmpty();
        assertThat((Boolean) JsonPath.read(call(get(BASE + "/" + id), 200).getContentAsString(), "$.retired"))
                .isFalse();
        assertThat((Integer) JsonPath.read(call(get(BASE).queryParam("q", name), 200).getContentAsString(),
                "$.totalElements")).isEqualTo(1);
        // An active operative stays as it is, without a further entry, and answers 204 as well.
        call(bearer(delete(url), alice, "player"), 204);
        assertThat(historyOf(id, null)).containsExactly("Restored operative", "Retired operative",
                "Created operative");

        for (String role : new String[] {"judge", "admin"}) {
            call(bearer(post(url), alice, "player"), 200);
            call(bearer(delete(url), bob, role), 204);
            assertThat((Boolean) JsonPath.read(call(get(BASE + "/" + id), 200).getContentAsString(), "$.retired"))
                    .isFalse();
        }
    }

    @Test
    void theReactivationIsDeniedToOthersAndReportsMissingOperatives() throws Exception {
        String id = create(alice, uniqueName());
        String url = BASE + "/" + id + "/retirement";
        call(bearer(post(url), alice, "player"), 200);

        call(delete(url), 401);
        call(bearer(delete(url), bob, "player"), 403);
        call(bearer(delete(url), orga, "orga"), 403);
        call(bearer(delete(BASE + "/" + UUID.randomUUID() + "/retirement"), alice, "player"), 404);
        call(bearer(delete(url), alice, "player").queryParam("faction", "other-faction"), 404);
        call(bearer(delete(url), alice, "player").queryParam("faction", "nobody"), 404);
        call(bearer(delete(BASE + "/not-a-uuid/retirement"), alice, "player"), 400);
        assertThat((Boolean) JsonPath.read(call(get(BASE + "/" + id), 200).getContentAsString(), "$.retired"))
                .isTrue();
    }

    @Test
    void ownersJudgesAndAdminsDeleteButOrgaDoesNot() throws Exception {
        String byJudge = create(alice, uniqueName());
        String byAdmin = create(alice, uniqueName());

        call(bearer(delete(BASE + "/" + byJudge), orga, "orga"), 403);
        call(bearer(delete(BASE + "/" + byJudge), bob, "judge"), 204);
        call(bearer(delete(BASE + "/" + byAdmin), bob, "admin"), 204);

        assertThat((String) JsonPath.read(call(get(BASE + "/" + byAdmin), 200).getContentAsString(), "$.name"))
                .isEqualTo("pseudonym-" + byAdmin.replace("-", ""));
    }

    @Test
    void aFrozenOperativeAcceptsOnlyItsReactivationAndIsNormalAfterwards() throws Exception {
        String id = create(alice, uniqueName());
        String url = BASE + "/" + id;
        call(bearer(delete(url), alice, "player"), 204);
        String pseudonym = "pseudonym-" + id.replace("-", "");

        MockHttpServletResponse frozen = call(bearer(put(url), orga, "orga").contentType(MEDIA_TYPE)
                .header("Accept-Language", "de").content(body("Renamed-Again")), 409);
        assertThat(frozen.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat((String) JsonPath.read(frozen.getContentAsString(), "$.title"))
                .isEqualTo("Agent pseudonymisiert");
        call(bearer(post(url + "/retirement"), orga, "orga"), 409);
        call(bearer(delete(url), bob, "judge"), 409);
        call(bearer(put(url), alice, "player").contentType(MEDIA_TYPE).content(body("Renamed-Again")), 409);
        // ORGA and other players may not reactivate it.
        call(bearer(delete(url + "/retirement"), orga, "orga"), 403);
        call(bearer(delete(url + "/retirement"), "other" + alice, "player"), 403);
        assertThat((String) JsonPath.read(call(get(url), 200).getContentAsString(), "$.name")).isEqualTo(pseudonym);

        call(bearer(delete(url + "/retirement"), bob, "judge"), 204);
        assertThat(historyOf(id, null)).first().isEqualTo("Restored operative");

        // Afterwards it is a normal operative of its owner with its pseudonym, changed under the normal rules.
        String changed = call(bearer(put(url), orga, "orga").contentType(MEDIA_TYPE).content(body(pseudonym)), 200)
                .getContentAsString();
        assertThat((Boolean) JsonPath.read(changed, "$.retired")).isFalse();
        assertThat((String) JsonPath.read(changed, "$.occupation")).isEqualTo("Realm Runner");
        assertThat((String) JsonPath.read(changed, "$.owner")).isEqualTo(profileId(alice));
        String renamed = call(bearer(put(url), alice, "player").contentType(MEDIA_TYPE)
                .content(body("Again-" + id.substring(0, 6))), 200).getContentAsString();
        assertThat((String) JsonPath.read(renamed, "$.name")).isEqualTo("Again-" + id.substring(0, 6));
    }

    @Test
    void deletingPseudonymizesTheOperative() throws Exception {
        String id = create(alice, uniqueName());
        String url = BASE + "/" + id;

        call(bearer(delete(url), alice, "player"), 204);

        String privileged = call(bearer(get(url), orga, "orga"), 200).getContentAsString();
        assertThat((String) JsonPath.read(privileged, "$.name")).isEqualTo("pseudonym-" + id.replace("-", ""));
        // The pseudonymized operative stays assigned to its player (ADR-041).
        assertThat((String) JsonPath.read(privileged, "$.owner")).isEqualTo(profileId(alice));
        assertThat((Boolean) JsonPath.read(privileged, "$.retired")).isTrue();
        assertThat(privileged).doesNotContain("\"description\"").doesNotContain("\"portraitUrl\"");
        // Neither the detail nor the list tells anybody else whose operative was deleted.
        for (String other : new String[] {call(get(url), 200).getContentAsString(),
                call(bearer(get(url), "other" + alice, "player"), 200).getContentAsString(),
                call(get(BASE).queryParam("includeDeleted", "true").queryParam("q", id.replace("-", "")), 200)
                        .getContentAsString()}) {
            assertThat(other).contains("pseudonym-").doesNotContain("\"owner\"", "\"ownerName\"", profileId(alice));
        }
        // The owner changes it only after the reactivation.
        call(bearer(put(url), alice, "player").contentType(MEDIA_TYPE).content(body("Back-Again")), 409);
    }

    @Test
    void uploadedPortraitsArePrefixedWithTheContextPath() throws Exception {
        // The DCIS runs at the root context; a deployment below a context path still gets usable portrait URLs.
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

    // ---- faction (tenant) of the request, ADR-043 ----

    private List<String> names(final String prefix, final String faction) throws Exception {
        var list = get(BASE).accept(MEDIA_TYPE).queryParam("q", prefix);
        if (faction != null) {
            list.queryParam("faction", faction);
        }
        return JsonPath.read(call(list, 200).getContentAsString(), "$.content[*].name");
    }

    @Test
    void listsAndCreationUseTheFactionOfTheRequestOrTheDefault() throws Exception {
        String prefix = "Tenant" + UUID.randomUUID().toString().substring(0, 6);
        String home = prefix + "-home";
        String other = prefix + "-other";
        create(alice, home);
        MockHttpServletResponse created = call(bearer(post(BASE), alice, "player").queryParam("faction", "other-faction")
                .contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(body(other)), 201);
        // the location identifies the operative by its id alone
        assertThat(created.getHeader(HttpHeaders.LOCATION))
                .endsWith(BASE + "/" + JsonPath.read(created.getContentAsString(), "$.id")).doesNotContain("?");

        assertThat(names(prefix, null)).containsExactly(home);
        assertThat(names(prefix, "delphi-council")).containsExactly(home);
        assertThat(names(prefix, "other-faction")).containsExactly(other);
    }

    @Test
    void theStoredOperativeDeterminesTheFactionOfOneOperative() throws Exception {
        MockHttpServletResponse created = call(bearer(post(BASE), alice, "player")
                .queryParam("faction", "other-faction").contentType(MEDIA_TYPE).content(body(uniqueName())), 201);
        String id = JsonPath.read(created.getContentAsString(), "$.id");
        String url = BASE + "/" + id;
        String renamed = "Still-" + id.substring(0, 8);

        // without the parameter the operative decides; the faction can not be changed with a later request
        call(get(url), 200);
        call(bearer(put(url), alice, "player").contentType(MEDIA_TYPE).content(body(renamed)), 200);
        call(bearer(put(url), alice, "player").queryParam("faction", "other-faction").contentType(MEDIA_TYPE)
                .content(body(renamed)), 200);
        assertThat(names(renamed, "other-faction")).containsExactly(renamed);
        assertThat(names(renamed, null)).isEmpty();

        call(bearer(post(url + "/retirement"), alice, "player").queryParam("faction", "other-faction"), 200);
        call(bearer(delete(url), alice, "player"), 204);
    }

    // ---- history of the operative (ADR-053, ADR-007) ----

    private List<String> historyOf(final String id, final String token, final String... query) throws Exception {
        var request = get(BASE + "/" + id + "/history").accept(MEDIA_TYPE);
        for (int i = 0; i < query.length; i += 2) {
            request.queryParam(query[i], query[i + 1]);
        }
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, auth(token));
        }
        return JsonPath.read(call(request, 200).getContentAsString(), "$.content[*].data");
    }

    private MockHttpServletResponse addEntry(final String id, final String token, final String type,
                                             final String data, final int status) throws Exception {
        var request = post(BASE + "/" + id + "/history").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"type\":\"" + type + "\",\"data\":\"" + data + "\"}");
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, auth(token));
        }
        return call(request, status);
    }

    @Test
    void everyChangeWritesItsEntryWithTheDefaultOrTheGivenText() throws Exception {
        MockHttpServletResponse created = call(bearer(post(BASE), alice, "player").contentType(MEDIA_TYPE)
                .header("Accept-Language", "de").content(body(uniqueName())), 201);
        String id = JsonPath.read(created.getContentAsString(), "$.id");
        String url = BASE + "/" + id;

        call(bearer(put(url), alice, "player").contentType(MEDIA_TYPE).content(
                body("Renamed-" + id.substring(0, 6)).replace("}", ",\"historyEntry\":\" Synthetic rename \"}")),
                200);
        call(bearer(put(url), alice, "player").contentType(MEDIA_TYPE).content(
                body("Again-" + id.substring(0, 6)).replace("}", ",\"historyEntry\":\"\"}")), 200);
        call(bearer(post(url + "/retirement"), alice, "player"), 200);

        // The default text is English, also for a request in German (ADR-053).
        assertThat(historyOf(id, null)).containsExactly("Retired operative", "Modified operative",
                "Synthetic rename", "Created operative");
        MockHttpServletResponse page = call(bearer(get(url + "/history"), alice, "player")
                .queryParam("size", "2").queryParam("page", "1"), 200);
        assertThat((List<String>) JsonPath.read(page.getContentAsString(), "$.content[*].data"))
                .containsExactly("Synthetic rename", "Created operative");
        assertThat((Integer) JsonPath.read(page.getContentAsString(), "$.totalElements")).isEqualTo(4);
        assertThat((String) JsonPath.read(page.getContentAsString(), "$.content[0].type")).isEqualTo("public");
        assertThat((String) JsonPath.read(page.getContentAsString(), "$.content[0].creator"))
                .isEqualTo(profileId(alice));
        assertThat((String) JsonPath.read(page.getContentAsString(), "$.content[0].creatorName")).isEqualTo(alice);
        assertThat(page.getContentAsString()).doesNotContain("\"deleted\"");
        // a too long text stores nothing
        call(bearer(put(url), orga, "orga").contentType(MEDIA_TYPE).content(
                body("Long-" + id.substring(0, 6)).replace("}", ",\"historyEntry\":\"" + "x".repeat(5001) + "\"}")),
                422);
        assertThat(historyOf(id, null)).hasSize(4);
    }

    @Test
    void theDeletionErasesOnlyTheTextsThatTheOwnerTyped() throws Exception {
        String id = create(alice, uniqueName());
        String url = BASE + "/" + id;
        call(bearer(put(url), alice, "player").contentType(MEDIA_TYPE).content(
                body("Renamed-" + id.substring(0, 6)).replace("}", ",\"historyEntry\":\"Note of " + alice + "\"}")),
                200);
        addEntry(id, "judge_judge", "secret", "judge-secret", 201);

        call(bearer(delete(url), alice, "player"), 204);

        MockHttpServletResponse history = call(get(url + "/history").header(HttpHeaders.AUTHORIZATION,
                auth("orga_orga")), 200);
        assertThat((List<String>) JsonPath.read(history.getContentAsString(), "$.content[*].data")).containsExactly(
                "Deleted operative", "judge-secret", "Removed at the deletion of the operative", "Created operative");
        // The entries keep their creator, whom only the owner, the managers, and the creator see (ADR-053).
        assertThat((List<String>) JsonPath.read(history.getContentAsString(), "$.content[*].creatorName"))
                .containsExactly(alice, "judge", alice, alice);
        assertThat(call(get(url + "/history"), 200).getContentAsString())
                .doesNotContain("\"creator\":\"", profileId(alice));
    }

    @Test
    void theCreatorIsShownToPrivilegedCallersTheOwnerAndTheCreatorOnly() throws Exception {
        String id = create(alice, uniqueName());
        String handler = "handler" + alice.substring(5);
        addEntry(id, handler + "_handler", "public", "handler-public", 201);

        List<String> creators = List.of();
        java.util.Map<String, List<String>> seen = new java.util.LinkedHashMap<>();
        for (String token : new String[] {null, bob + "_player", "other" + alice.substring(5) + "_handler",
                alice + "_player", handler + "_handler", "orga_orga", "judge_judge", "admin_admin"}) {
            var request = get(BASE + "/" + id + "/history").accept(MEDIA_TYPE);
            if (token != null) {
                request.header(HttpHeaders.AUTHORIZATION, auth(token));
            }
            String json = call(request, 200).getContentAsString();
            creators = JsonPath.read(json, "$.content[*].creatorName");
            assertThat((List<String>) JsonPath.read(json, "$.content[*].creator")).hasSameSizeAs(creators);
            seen.put(String.valueOf(token), creators);
        }

        assertThat(seen.get("null")).isEmpty();
        assertThat(seen.get(bob + "_player")).isEmpty();
        assertThat(seen.get("other" + alice.substring(5) + "_handler")).isEmpty();
        assertThat(seen.get(handler + "_handler")).containsExactly(handler);
        assertThat(seen.get(alice + "_player")).containsExactly(handler, alice);
        for (String privileged : new String[] {"orga_orga", "judge_judge", "admin_admin"}) {
            assertThat(seen.get(privileged)).containsExactly(handler, alice);
        }
    }

    @Test
    void theRolesDecideWhichEntriesAreReadAndAdded() throws Exception {
        String id = create(alice, uniqueName());
        String handler = "handler" + alice.substring(5);

        addEntry(id, "judge_judge", "public", "judge-public", 201);
        addEntry(id, "judge_judge", "secret", "judge-secret", 201);
        addEntry(id, "admin_admin", "private", "admin-private", 201);
        addEntry(id, "orga_orga", "secret", "orga-secret", 201);
        addEntry(id, handler + "_handler", "private", "handler-private", 201);
        MockHttpServletResponse added = addEntry(id, handler + "_handler", "public", "handler-public", 201);
        assertThat((String) JsonPath.read(added.getContentAsString(), "$.creator")).isEqualTo(profileId(handler));
        // The list names the creator by the name of the user profile as well (ADR-056).
        assertThat((List<String>) JsonPath.read(call(bearer(get(BASE + "/" + id + "/history"), handler, "handler"),
                200).getContentAsString(), "$.content[?(@.data == 'handler-public')].creatorName"))
                .containsExactly(handler);

        // forbidden types and roles
        addEntry(id, "orga_orga", "public", "orga-public", 403);
        addEntry(id, handler + "_handler", "secret", "handler-secret", 403);
        addEntry(id, alice + "_player", "public", "owner-public", 403);
        addEntry(id, null, "public", "anonymous-public", 401);
        addEntry(id, "judge_judge", "supreme", "unknown type", 400);
        addEntry(id, "judge_judge", "public", " ", 422);
        call(post(BASE + "/" + id + "/history").header(HttpHeaders.AUTHORIZATION, auth("judge_judge"))
                .contentType(MEDIA_TYPE).content("{\"data\":\"no type\"}"), 422);

        List<String> anonymous = historyOf(id, null);
        List<String> owner = historyOf(id, alice + "_player");
        List<String> other = historyOf(id, bob + "_player");
        List<String> ownHandler = historyOf(id, handler + "_handler");
        List<String> privileged = historyOf(id, "orga_orga");

        assertThat(anonymous).containsExactly("handler-public", "judge-public", "Created operative");
        assertThat(other).isEqualTo(anonymous);
        assertThat(owner).containsExactly("handler-public", "handler-private", "admin-private", "judge-public",
                "Created operative");
        assertThat(ownHandler).containsExactly("handler-public", "handler-private", "judge-public",
                "Created operative");
        assertThat(privileged).containsExactly("handler-public", "handler-private", "orga-secret", "admin-private",
                "judge-secret", "judge-public", "Created operative");
        assertThat(historyOf(id, "judge_judge")).isEqualTo(privileged);
        assertThat(historyOf(id, "orga_orga", "type", "secret")).containsExactly("orga-secret", "judge-secret");
        assertThat(historyOf(id, bob + "_player", "type", "secret")).isEmpty();
        assertThat(historyOf(id, handler + "_handler", "type", "private")).containsExactly("handler-private");
        assertThat(historyOf(id, null, "type", " ")).isEqualTo(anonymous);
        call(get(BASE + "/" + id + "/history").queryParam("type", "supreme"), 400);
    }

    @Test
    void deletedEntriesAreShownOnRequestToAdminJudgeAndOrgaOnly() throws Exception {
        String id = create(alice, uniqueName());
        historyEntries.append(HistoryEntry.builder().ownerType(HistoryOwnerType.OPERATIVE).ownerId(UUID.fromString(id))
                .data("deleted-entry").created(java.time.OffsetDateTime.now())
                .deleted(java.time.OffsetDateTime.now()).build());

        for (String token : new String[] {null, alice + "_player", "orga_orga", "judge_judge"}) {
            assertThat(historyOf(id, token)).containsExactly("Created operative");
        }
        for (String token : new String[] {"orga_orga", "judge_judge", "admin_admin"}) {
            MockHttpServletResponse page = call(get(BASE + "/" + id + "/history").queryParam("includeDeleted", "true")
                    .header(HttpHeaders.AUTHORIZATION, auth(token)), 200);
            assertThat((List<String>) JsonPath.read(page.getContentAsString(), "$.content[*].data"))
                    .contains("deleted-entry", "Created operative");
            assertThat(page.getContentAsString()).contains("\"deleted\"");
        }
        call(get(BASE + "/" + id + "/history").queryParam("includeDeleted", "true"), 403);
        call(bearer(get(BASE + "/" + id + "/history"), alice, "player").queryParam("includeDeleted", "true"), 403);
        call(bearer(get(BASE + "/" + id + "/history"), "handler1", "handler").queryParam("includeDeleted", "true"),
                403);
    }

    @Test
    void theHistoryOfAMissingOrForeignOperativeIsNotFound() throws Exception {
        String id = create(alice, uniqueName());

        call(get(BASE + "/" + UUID.randomUUID() + "/history"), 404);
        call(get(BASE + "/" + id + "/history").queryParam("faction", "other-faction"), 404);
        call(get(BASE + "/" + id + "/history").queryParam("faction", "delphi-council"), 200);
        addEntry(UUID.randomUUID().toString(), "judge_judge", "public", "nowhere", 404);
        call(post(BASE + "/" + id + "/history").queryParam("faction", "nobody")
                .header(HttpHeaders.AUTHORIZATION, auth("judge_judge")).contentType(MEDIA_TYPE)
                .content("{\"type\":\"public\",\"data\":\"x\"}"), 404);
    }

    // ---- the former personnel file ----

    @Test
    void theFormerPersonnelFileOfAnOperativeNoLongerExists() throws Exception {
        String id = create(alice, uniqueName());
        String path = BASE + "/" + id + "/missions";

        // The path is no public read any more, so an anonymous caller must authenticate first.
        mvc.perform(get(path).accept(MEDIA_TYPE)).andExpect(
                result -> assertThat(result.getResponse().getStatus()).isEqualTo(401));
        // A signed-in caller finds no resource there, whatever the role.
        for (String token : new String[] {alice + "_player", "orga_orga", "admin_admin"}) {
            mvc.perform(get(path).accept(MEDIA_TYPE).header(HttpHeaders.AUTHORIZATION, auth(token)))
                    .andExpect(result -> assertThat(result.getResponse().getStatus()).as(token).isEqualTo(404));
        }
        assertThat(contract.validateResponse(path, "GET", ContractResponse.status(404).build()))
                .as("the contract no longer lists the path").singleElement().asString()
                .endsWith("no documented path matches");
    }
}
