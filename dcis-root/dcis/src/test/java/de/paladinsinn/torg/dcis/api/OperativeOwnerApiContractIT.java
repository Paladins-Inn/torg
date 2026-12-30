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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
 * The owner of operatives in the REST API against the OpenAPI contract (ADR-041, contract version 1.5.0): ORGA,
 * JUDGE, and ADMIN assign every operative to another owner, who sees the owners in the history, who deletes, reactivates,
 * changes, and assigns an operative in which state, and a frozen operative takes manual history entries of ADMIN,
 * JUDGE, and ORGA only. All users are synthetic and created by their first request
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

    /** An operative that nobody owns and that is active again, for example one deleted before the present rule. */
    private String ownerless() throws Exception {
        String id = create(alice);
        call(bearer(delete(BASE + "/" + id), alice, "handler"), 204);
        jdbc.update("update dcis_operative set owner_profile_id = null where id = ?", UUID.fromString(id));
        call(bearer(delete(BASE + "/" + id + "/retirement"), judge, "judge"), 204);
        return id;
    }

    /** An operative of alice in the state: active, retired, or deleted. */
    private String operative(final String state) throws Exception {
        String id = create(alice);
        if ("retired".equals(state)) {
            call(bearer(post(BASE + "/" + id + "/retirement"), alice, "handler"), 200);
        } else if ("deleted".equals(state)) {
            call(bearer(delete(BASE + "/" + id), alice, "handler"), 204);
        }
        return id;
    }

    /** The texts of the history of a user profile that its owner reads. */
    private List<String> profileHistory(final String profile, final String user) throws Exception {
        MockHttpServletResponse response = mvc.perform(bearer(get("/api/user-profile/" + profile + "/history"), user,
                "handler").accept(MEDIA_TYPE)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        return JsonPath.read(response.getContentAsString(), "$.content[*].data");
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
    void theContractHasVersion130AndIsValid() throws Exception {
        assertThat(contract.problems()).isEmpty();
        assertThat(Files.readString(SPECIFICATION)).contains("  version: 1.5.0\n");
    }

    @Test
    void judgesAndAdminsGiveAnOperativeWithoutOwnerTheProfileOfAHandler() throws Exception {
        String carolProfile = profile(carol, "handler");
        String id = ownerless();

        String assigned = assign(id, judge, "judge", "{\"owner\":\"" + carolProfile + "\"}", 200)
                .getContentAsString();

        // The judge sees the new owner in the answer (ADR-041).
        assertThat((String) JsonPath.read(assigned, "$.owner")).isEqualTo(carolProfile);
        assertThat(history(id, orga, "orga")).containsOnlyOnce("Assigned operative to a new owner",
                "Changed owner: from none to " + carolProfile);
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
        assertThat(history(next, orga, "orga")).containsOnlyOnce("Returned",
                "Changed owner: from none to " + carolProfile);
    }

    @Test
    void noPlayerAssignsAnOperativeWithoutOwner() throws Exception {
        String carolProfile = profile(carol, "handler");
        String id = ownerless();
        String body = "{\"owner\":\"" + carolProfile + "\"}";

        assign(id, alice, "handler", body, 403);
        assign(id, carol, "handler", body, 403);
        assign(id, "cmd" + carol, "commander", body, 403);
        call(put(BASE + "/" + id + "/owner").contentType(MEDIA_TYPE).content(body), 401);
        assertThat(jdbc.queryForObject("select owner_profile_id from dcis_operative where id = ?", UUID.class,
                UUID.fromString(id))).isNull();
    }

    /** Role, state, and the answers of DELETE, DELETE retirement, PUT, and PUT owner. */
    @ParameterizedTest(name = "{0} on {1}: delete={2}, reactivate={3}, change={4}, assign={5}")
    @CsvSource({
            "owner,     active,  204, 204, 200, 403",
            "owner,     retired, 204, 204, 200, 403",
            "owner,     deleted, 409, 204, 409, 403",
            "player,    active,  403, 403, 403, 403",
            "player,    retired, 403, 403, 403, 403",
            "player,    deleted, 403, 403, 403, 403",
            "commander, active,  403, 403, 403, 403",
            "commander, deleted, 403, 403, 403, 403",
            "orga,      active,  403, 403, 200, 200",
            "orga,      retired, 403, 403, 200, 200",
            "orga,      deleted, 403, 403, 409, 200",
            "judge,     active,  204, 204, 403, 200",
            "judge,     retired, 204, 204, 403, 200",
            "judge,     deleted, 409, 204, 403, 200",
            "admin,     active,  204, 204, 200, 200",
            "admin,     retired, 204, 204, 200, 200",
            "admin,     deleted, 409, 204, 409, 200",
            "anonymous, active,  401, 401, 401, 401",
            "anonymous, deleted, 401, 401, 401, 401"})
    void theRoleAndTheStateDecide(final String role, final String state, final int delete, final int reactivate,
                                  final int change, final int assign) throws Exception {
        String group = "owner".equals(role) || "player".equals(role) ? "handler" : role;
        String user = "owner".equals(role) ? alice : role + carol;
        String carolProfile = profile(carol, "handler");
        String target = "{\"owner\":\"" + ("player".equals(role) ? profile(user, group) : carolProfile) + "\"}";

        call(as(user, group, delete(BASE + "/" + operative(state))), delete);
        call(as(user, group, delete(BASE + "/" + operative(state) + "/retirement")), reactivate);
        call(as(user, group, put(BASE + "/" + operative(state))).contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"name\":\"Changed-" + UUID.randomUUID().toString().substring(0, 8)
                        + "\",\"cosm\":\"core-earth\"}"), change);
        call(as(user, group, put(BASE + "/" + operative(state) + "/owner")).contentType(MEDIA_TYPE)
                .accept(MEDIA_TYPE).content(target), assign);
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B as(final String user, final String group,
                                                                             final B request) {
        return "anonymous".equals(group) ? request : bearer(request, user, group);
    }

    @Test
    void anAssignedDeletedOperativeStaysDeletedUntilTheNewOwnerReactivatesIt() throws Exception {
        String carolProfile = profile(carol, "handler");
        String body = "{\"owner\":\"" + carolProfile + "\"}";
        String id = operative("deleted");
        String url = BASE + "/" + id;

        String assigned = assign(id, orga, "orga", body, 200).getContentAsString();
        assertThat((Boolean) JsonPath.read(assigned, "$.retired")).isTrue();
        assertThat((String) JsonPath.read(assigned, "$.name")).startsWith("pseudonym-");
        // The former owner has no rights any more.
        call(bearer(put(url), alice, "handler").contentType(MEDIA_TYPE).content("{\"name\":\"Mine\"}"), 403);
        call(bearer(post(url + "/retirement"), alice, "handler"), 403);
        call(bearer(delete(url), alice, "handler"), 403);
        call(bearer(delete(url + "/retirement"), alice, "handler"), 403);

        call(bearer(delete(url + "/retirement"), carol, "handler"), 204);
        String changed = call(bearer(put(url), carol, "handler").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"name\":\"Carol-Second\",\"description\":\"A new life\"}"), 200).getContentAsString();
        assertThat((String) JsonPath.read(changed, "$.name")).isEqualTo("Carol-Second");
        assertThat((String) JsonPath.read(changed, "$.description")).isEqualTo("A new life");
        assertThat((Boolean) JsonPath.read(changed, "$.retired")).isFalse();
    }

    @Test
    void onlyWhoSeesTheOwnerReadsTheOwnersInTheHistory() throws Exception {
        String carolProfile = profile(carol, "handler");
        String id = create(alice);
        String aliceProfile = profileId(alice);
        assign(id, orga, "orga", "{\"owner\":\"" + carolProfile + "\"}", 200);
        String owners = "Changed owner: from " + aliceProfile + " to " + carolProfile;

        assertThat(history(id, orga, "orga")).contains(owners, "Assigned operative to a new owner");
        assertThat(history(id, judge, "judge")).contains(owners);
        assertThat(history(id, "admin" + carol, "admin")).contains(owners);
        assertThat(history(id, carol, "handler")).contains(owners);
        // The former owner, other handlers, anonymous callers, and the user who assigned it without the role.
        for (String[] other : new String[][] {{alice, "handler"}, {"bob" + carol, "handler"}, {orga, "handler"}}) {
            assertThat(history(id, other[0], other[1])).contains("Assigned operative to a new owner")
                    .doesNotContain(owners);
        }
        assertThat(call(get(BASE + "/" + id + "/history").accept(MEDIA_TYPE), 200).getContentAsString())
                .contains("Assigned operative to a new owner").doesNotContain(aliceProfile, carolProfile);
        assertThat(call(bearer(get(BASE + "/" + id + "/history"), alice, "handler").accept(MEDIA_TYPE), 200)
                .getContentAsString()).doesNotContain(carolProfile);

        // Both user profiles have an entry that names the operative and not the other handler.
        assertThat(profileHistory(aliceProfile, alice)).contains("Handed over an operative: " + id)
                .noneMatch(text -> text.contains(carolProfile));
        assertThat(profileHistory(carolProfile, carol)).contains("Took over an operative: " + id)
                .noneMatch(text -> text.contains(aliceProfile));
        assertThat(jdbc.queryForList("select creator_profile_id from torg_user_profile_history where data like ?",
                UUID.class, "%an operative: " + id)).hasSize(2)
                .containsOnly(UUID.fromString(profileId(orga)));
    }

    /** The history before the assignment: private entries stay with their creator, and creators stay hidden. */
    @Test
    void theNewOwnerReadsNothingPrivateFromBeforeTheAssignment() throws Exception {
        String carolProfile = profile(carol, "handler");
        String id = create(alice);
        String aliceProfile = profileId(alice);
        note(id, alice, "Private note of the first owner");
        note(id, carol, "Private note of the later owner");
        assign(id, orga, "orga", "{\"owner\":\"" + carolProfile + "\"}", 200);
        note(id, orga, "orga", "Private note after the assignment");

        String forCarol = call(bearer(get(BASE + "/" + id + "/history"), carol, "handler").accept(MEDIA_TYPE), 200)
                .getContentAsString();
        assertThat((List<String>) JsonPath.read(forCarol, "$.content[*].data")).containsExactlyInAnyOrder(
                "Private note after the assignment", "Assigned operative to a new owner",
                "Changed owner: from " + aliceProfile + " to " + carolProfile, "Private note of the later owner",
                "Created operative");
        // The text of the older public entry shows, its creator does not; the UUID appears in the assignment only.
        assertThat((List<String>) JsonPath.read(forCarol,
                "$.content[?(@.data == 'Created operative')].creator")).isEmpty();
        assertThat((List<String>) JsonPath.read(forCarol, "$.content[*].creator")).doesNotContain(aliceProfile);
        assertThat((List<String>) JsonPath.read(forCarol, "$.content[*].creatorName")).doesNotContain(alice);
        // The former owner keeps the own private entry and nothing else that is private.
        assertThat(history(id, alice, "handler")).containsExactlyInAnyOrder("Private note of the first owner",
                "Assigned operative to a new owner", "Created operative");
        assertThat(history(id, orga, "orga")).contains("Private note of the first owner",
                "Private note of the later owner");

        // Back to the first owner: only the last assignment counts, besides the own entries.
        assign(id, orga, "orga", "{\"owner\":\"" + aliceProfile + "\"}", 200);
        assertThat(history(id, alice, "handler")).contains("Private note of the first owner",
                "Changed owner: from " + carolProfile + " to " + aliceProfile)
                .doesNotContain("Private note of the later owner", "Private note after the assignment",
                        "Changed owner: from " + aliceProfile + " to " + carolProfile);
    }

    /** A judge deletes: the texts of the present owner go, those of the former owner and of others stay (ADR-041). */
    @Test
    void theDeletionByAJudgeErasesTheTextsOfThePresentOwnerOnly() throws Exception {
        String carolProfile = profile(carol, "handler");
        String id = create(alice);
        note(id, alice, "Text of the former owner");
        assign(id, orga, "orga", "{\"owner\":\"" + carolProfile + "\",\"historyEntry\":\"Text of the orga\"}", 200);
        note(id, carol, "Text of the present owner");
        call(bearer(put(BASE + "/" + id), carol, "handler").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"name\":\"Carol-Erased\",\"historyEntry\":\"Renamed to Carol-Erased\"}"), 200);

        call(bearer(delete(BASE + "/" + id), judge, "judge"), 204);

        assertThat(history(id, orga, "orga")).containsExactlyInAnyOrder("Created operative",
                "Text of the former owner", "Text of the orga",
                "Changed owner: from " + profileId(alice) + " to " + carolProfile,
                "Removed at the deletion of the operative", "Removed at the deletion of the operative",
                "Deleted operative");
        assertThat(jdbc.queryForList("select creator_profile_id from history_entry where owner_id = ? and data = ?",
                UUID.class, UUID.fromString(id), "Removed at the deletion of the operative"))
                .containsExactly(UUID.fromString(carolProfile), UUID.fromString(carolProfile));
    }

    /** A row of an older instance has no time: the first owner reads everything, everybody else is restricted. */
    @Test
    void anOwnerSinceAnUnknownTimeReadsThePrivateHistoryOnlyAsTheFirstOwner() throws Exception {
        String carolProfile = profile(carol, "handler");
        String id = create(alice);
        note(id, "bob" + carol, "Private note of another handler");
        jdbc.update("update dcis_operative set owner_since = null where id = ?", UUID.fromString(id));
        assertThat(history(id, alice, "handler")).contains("Private note of another handler");

        assign(id, orga, "orga", "{\"owner\":\"" + carolProfile + "\"}", 200);
        jdbc.update("update dcis_operative set owner_since = null where id = ?", UUID.fromString(id));
        assertThat(history(id, carol, "handler")).doesNotContain("Private note of another handler")
                .noneMatch(text -> text.startsWith("Changed owner"));
    }

    private void note(final String id, final String user, final String text) throws Exception {
        note(id, user, "handler", text);
    }

    private void note(final String id, final String user, final String group, final String text) throws Exception {
        call(bearer(post(BASE + "/" + id + "/history"), user, group).contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"type\":\"private\",\"data\":\"" + text + "\"}"), 201);
    }

    @Test
    void theOwnerOfTheHistoryIsFoundInTheProfileListByItsUuid() throws Exception {
        String carolProfile = profile(carol, "handler");
        for (String[] manager : new String[][] {{orga, "orga"}, {judge, "judge"}, {"admin" + carol, "admin"}}) {
            assertThat(profileSearch(carolProfile.toUpperCase(java.util.Locale.ROOT), manager[0], manager[1]))
                    .containsExactly(carolProfile);
            assertThat(profileSearch(UUID.randomUUID().toString(), manager[0], manager[1])).isEmpty();
            assertThat(profileSearch(carolProfile.substring(0, 13), manager[0], manager[1])).isEmpty();
        }
        assertThat(profileSearch(carolProfile, alice, "handler")).isEmpty();
        jdbc.update("update torg_user_profile set locked = now() where id = ?", UUID.fromString(carolProfile));
        assertThat(profileSearch(carolProfile, orga, "orga")).containsExactly(carolProfile);
        jdbc.update("update torg_user_profile set locked = null where id = ?", UUID.fromString(carolProfile));
    }

    private List<String> profileSearch(final String text, final String user, final String group) throws Exception {
        MockHttpServletResponse response = mvc.perform(bearer(get("/api/user-profile"), user, group)
                .queryParam("text", text).accept(MEDIA_TYPE)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).doesNotContain("email", "discordId", "issuer", "subject");
        return JsonPath.read(response.getContentAsString(), "$.content[*].id");
    }

    @Test
    void thePresentOwnerAgainChangesNothingAndARefusalLeavesNoTrace() throws Exception {
        String id = create(alice);
        String aliceProfile = profileId(alice);
        List<String> before = history(id, orga, "orga");

        assertThat((String) JsonPath.read(assign(id, orga, "orga", "{\"owner\":\"" + aliceProfile
                + "\",\"historyEntry\":\"Again\"}", 200).getContentAsString(), "$.owner")).isEqualTo(aliceProfile);
        assign(id, orga, "orga", "{\"owner\":\"" + UUID.randomUUID() + "\"}", 422);

        assertThat(history(id, orga, "orga")).isEqualTo(before);
        assertThat(profileHistory(aliceProfile, alice)).noneMatch(text -> text.contains(id));
    }

    @Test
    void aMissingOperativeOrOneOfAnotherFactionIsNotFound() throws Exception {
        String body = "{\"owner\":\"" + profile(carol, "handler") + "\"}";
        String owned = create(alice);

        assign(UUID.randomUUID().toString(), judge, "judge", body, 404);
        call(bearer(put(BASE + "/" + owned + "/owner").queryParam("faction", "other-faction"), judge, "judge")
                .contentType(MEDIA_TYPE).content(body), 404);
    }

    @Test
    void theNewOwnerMustNotOwnAnOperativeOfTheSameName() throws Exception {
        String carolProfile = profile(carol, "handler");
        String name = "Twin-" + UUID.randomUUID().toString().substring(0, 8);
        String first = null;
        for (String user : new String[] {carol, alice}) {
            first = JsonPath.read(call(bearer(post(BASE), user, "handler").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                    .content("{\"name\":\"" + name + "\",\"cosm\":\"core-earth\"}"), 201)
                    .getContentAsString(), "$.id");
        }

        assertThat(assign(first, orga, "orga", "{\"owner\":\"" + carolProfile + "\"}", 422).getContentAsString())
                .contains("name");
    }

    @Test
    void nobodyNamesAnOperativeLikeADeletedOne() throws Exception {
        String id = create(alice);
        assertThat(call(bearer(put(BASE + "/" + id), alice, "handler").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"name\":\"pseudonym-" + id.replace("-", "") + "\"}"), 422).getContentAsString())
                .contains("reserved");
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
                .accept(MEDIA_TYPE).content("{\"type\":\"public\",\"data\":\"Note of the owner\"}"), 409);
        assertThat((String) JsonPath.read(refused.getContentAsString(), "$.title"))
                .isEqualTo("Operative pseudonymized");
        assertThat(history(id, orga, "orga")).contains("Note of orga", "Note of judge", "Note of admin")
                .doesNotContain("Note of the owner");
    }

    /** The new owner reads the older legal entries without their creators, and nothing else that is private (ADR-053). */
    @Test
    void theNewOwnerReadsTheFormerConsentsButNotWhoGaveThem() throws Exception {
        String carolProfile = profile(carol, "handler");
        String id = create(alice);
        String aliceProfile = profileId(alice);
        note(id, alice, "Private note of the first owner");
        for (int round = 0; round < 2; round++) {
            call(bearer(put(BASE + "/" + id + "/news-consent"), alice, "handler").contentType(MEDIA_TYPE)
                    .content("{\"declaration\":\"2026-12-31\",\"language\":\"en\",\"confirmed\":true}"), 204);
            if (round == 0) {
                call(bearer(delete(BASE + "/" + id + "/news-consent"), alice, "handler"), 204);
            }
        }
        assign(id, orga, "orga", "{\"owner\":\"" + carolProfile + "\"}", 200);
        String granted = "Granted the consent to be named in Core Earth News, declaration 2026-12-31";
        String[] legal = {granted, "Withdrew the consent to be named in Core Earth News", granted,
            "Ended the consent to be named in Core Earth News: assigned to another handler"};
        String owners = "Changed owner: from " + aliceProfile + " to " + carolProfile;

        String all = call(bearer(get(BASE + "/" + id + "/history?type=private"), carol, "handler").accept(MEDIA_TYPE),
                200).getContentAsString();
        assertThat((List<String>) JsonPath.read(all, "$.content[*].data")).hasSize(5).contains(legal).contains(owners);
        assertThat((Integer) JsonPath.read(all, "$.totalElements")).isEqualTo(5);
        assertThat((List<String>) JsonPath.read(all, "$.content[*].creator")).doesNotContain(aliceProfile);
        assertThat(all).doesNotContain(alice);
        String page = call(bearer(get(BASE + "/" + id + "/history?type=private&page=1&size=2"), carol, "handler")
                .accept(MEDIA_TYPE), 200).getContentAsString();
        assertThat((List<String>) JsonPath.read(page, "$.content[*].data")).hasSize(2);
        assertThat((Integer) JsonPath.read(page, "$.totalElements")).isEqualTo(5);

        assertThat(history(id, "bob" + carol, "handler")).doesNotContain(legal).doesNotContain(owners);
        assertThat(history(id, alice, "handler")).as("only what this user wrote").contains(granted, legal[1])
                .doesNotContain(legal[3]);
        // Without a known time of the assignment, the legal entries stay readable.
        jdbc.update("UPDATE dcis_operative SET owner_since = NULL WHERE id = ?", UUID.fromString(id));
        assertThat(history(id, carol, "handler")).contains(legal).doesNotContain("Private note of the first owner")
                .doesNotContain(owners);
    }
}
