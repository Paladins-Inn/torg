/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The owner of operatives in the REST API against the OpenAPI contract (ADR-041, contract version 1.1.0): JUDGE and
 * ADMIN give an active operative without owner a new owner, judges see the owner, and a frozen operative takes manual
 * history entries of ADMIN, JUDGE, and ORGA only. All users are synthetic and created by their first request
 * (ADR-056).
 */
class OperativeOwnerApiContractIT extends BearerTokenApiTestSupport {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "operatives-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/operative";
    private static final String REALM = "owners";

    private static OpenApiContract contract;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private String alice;
    private String carol;
    private String judge;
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
        carol = "carol" + run;
        judge = "judge" + run;
        orga = "orga" + run;
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(
            final B request, final String user, final String group) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_" + group + "_" + REALM);
    }

    /** The id of the user profile that the first request of the user created (ADR-056). */
    private String profileId(final String user) {
        return jdbc.queryForObject("select id from torg_user_profile where issuer = ? and subject = ?", UUID.class,
                ISSUER_PREFIX + REALM, "sub-" + user).toString();
    }

    /** Creates the user profile of a user with the given groups by a first request. */
    private String profile(final String user, final String groups) throws Exception {
        call(bearer(get(BASE), user, groups), 200);
        return profileId(user);
    }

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

    private String create(final String user) throws Exception {
        String name = "Op-" + UUID.randomUUID().toString().substring(0, 8);
        MockHttpServletResponse response = call(bearer(post(BASE), user, "handler").contentType(MEDIA_TYPE)
                .accept(MEDIA_TYPE).content("{\"name\":\"" + name + "\",\"cosm\":\"core-earth\"}"), 201);
        return JsonPath.read(response.getContentAsString(), "$.id");
    }

    /** Creates an operative of alice, pseudonymizes it, and reactivates it: active and without owner. */
    private String ownerless() throws Exception {
        String id = create(alice);
        call(bearer(delete(BASE + "/" + id), alice, "handler"), 204);
        call(bearer(delete(BASE + "/" + id + "/retirement"), judge, "judge"), 204);
        return id;
    }

    private MockHttpServletResponse assign(final String id, final String user, final String group,
                                           final String body, final int status) throws Exception {
        return call(bearer(put(BASE + "/" + id + "/owner"), user, group).contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content(body), status);
    }

    private List<String> history(final String id, final String user, final String group) throws Exception {
        return JsonPath.read(call(bearer(get(BASE + "/" + id + "/history"), user, group).accept(MEDIA_TYPE), 200)
                .getContentAsString(), "$.content[*].data");
    }

    @Test
    void theContractHasVersion110AndIsValid() throws Exception {
        assertThat(contract.problems()).isEmpty();
        assertThat(Files.readString(SPECIFICATION)).contains("  version: 1.1.0\n");
    }

    @Test
    void judgesAndAdminsGiveAnOperativeWithoutOwnerTheProfileOfAHandler() throws Exception {
        String carolProfile = profile(carol, "handler");
        String id = ownerless();

        String assigned = assign(id, judge, "judge", "{\"owner\":\"" + carolProfile + "\"}", 200)
                .getContentAsString();

        // The judge sees the new owner in the answer (ADR-041).
        assertThat((String) JsonPath.read(assigned, "$.owner")).isEqualTo(carolProfile);
        assertThat(history(id, orga, "orga")).first().isEqualTo("Assigned operative to a new owner");
        // The new owner edits the operative and sees itself as owner.
        String changed = call(bearer(put(BASE + "/" + id), carol, "handler").contentType(MEDIA_TYPE)
                .accept(MEDIA_TYPE).content("{\"name\":\"Carol-Runner\",\"historyEntry\":\"Mine now\"}"), 200)
                .getContentAsString();
        assertThat((String) JsonPath.read(changed, "$.owner")).isEqualTo(carolProfile);
        assertThat((String) JsonPath.read(changed, "$.name")).isEqualTo("Carol-Runner");

        // An admin assigns the next one with an own text.
        String next = ownerless();
        assign(next, "admin" + carol, "admin", "{\"owner\":\"" + carolProfile + "\",\"historyEntry\":\"Returned\"}",
                200);
        assertThat(history(next, orga, "orga")).first().isEqualTo("Returned");
    }

    @Test
    void orgaTheFormerOwnerAndOtherHandlersMayNotAssignAnOwner() throws Exception {
        String carolProfile = profile(carol, "handler");
        String id = ownerless();
        String body = "{\"owner\":\"" + carolProfile + "\"}";

        assign(id, orga, "orga", body, 403);
        assign(id, alice, "handler", body, 403);
        assign(id, carol, "handler", body, 403);
        call(put(BASE + "/" + id + "/owner").contentType(MEDIA_TYPE).content(body), 401);
    }

    @Test
    void anOwnedOrFrozenOperativeGetsNoNewOwner() throws Exception {
        String carolProfile = profile(carol, "handler");
        String body = "{\"owner\":\"" + carolProfile + "\"}";
        String owned = create(alice);
        String frozen = create(alice);
        call(bearer(delete(BASE + "/" + frozen), alice, "handler"), 204);

        MockHttpServletResponse refused = assign(owned, judge, "judge", body, 409);
        assertThat((String) JsonPath.read(refused.getContentAsString(), "$.title"))
                .isEqualTo("Operative not assignable");
        assign(frozen, judge, "judge", body, 409);
        assign(UUID.randomUUID().toString(), judge, "judge", body, 404);
        call(bearer(put(BASE + "/" + owned + "/owner").queryParam("faction", "other-faction"), judge, "judge")
                .contentType(MEDIA_TYPE).content(body), 404);
    }

    @Test
    void theNewOwnerIsAnActiveHandlerProfile() throws Exception {
        String commander = profile("cmd" + carol, "commander");
        String id = ownerless();

        assertThat(assign(id, judge, "judge", "{}", 422).getContentAsString()).contains("owner");
        assign(id, judge, "judge", "{\"owner\":\"" + UUID.randomUUID() + "\"}", 422);
        assign(id, judge, "judge", "{\"owner\":\"" + commander + "\"}", 422);
        assign(id, judge, "judge", "{\"owner\":\"not-a-uuid\"}", 400);
        assertThat(history(id, orga, "orga")).first().isEqualTo("Restored operative");
    }

    @Test
    void judgesSeeTheOwnerOfAnOperative() throws Exception {
        String id = create(alice);
        String aliceProfile = profileId(alice);

        String asJudge = call(bearer(get(BASE + "/" + id), judge, "judge").accept(MEDIA_TYPE), 200)
                .getContentAsString();
        String asOther = call(bearer(get(BASE + "/" + id), carol, "handler").accept(MEDIA_TYPE), 200)
                .getContentAsString();

        assertThat((String) JsonPath.read(asJudge, "$.owner")).isEqualTo(aliceProfile);
        assertThat((String) JsonPath.read(asJudge, "$.ownerName")).isNotBlank();
        assertThat(asJudge).doesNotContain("\"notes\"");
        assertThat(asOther).doesNotContain("\"owner\"").doesNotContain("\"ownerName\"");
    }

    @Test
    void aFrozenOperativeTakesManualEntriesOfAdminsJudgesAndOrgaOnly() throws Exception {
        String id = create(alice);
        call(bearer(delete(BASE + "/" + id), alice, "handler"), 204);
        String url = BASE + "/" + id + "/history";

        for (String[] caller : new String[][] {{orga, "orga", "secret"}, {judge, "judge", "public"},
                {"admin" + carol, "admin", "private"}}) {
            call(bearer(post(url), caller[0], caller[1]).contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                    .content("{\"type\":\"" + caller[2] + "\",\"data\":\"Note of " + caller[1] + "\"}"), 201);
        }
        MockHttpServletResponse refused = call(bearer(post(url), alice, "handler").contentType(MEDIA_TYPE)
                .accept(MEDIA_TYPE).content("{\"type\":\"public\",\"data\":\"Former owner\"}"), 409);
        assertThat((String) JsonPath.read(refused.getContentAsString(), "$.title"))
                .isEqualTo("Operative pseudonymized");
        assertThat(history(id, orga, "orga")).contains("Note of orga", "Note of judge", "Note of admin")
                .doesNotContain("Former owner");
    }
}
