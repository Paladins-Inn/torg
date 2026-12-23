/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The user profile resource against its authoritative OpenAPI contract (ADR-006, ADR-056). The login of the web UI
 * creates the profiles ({@link UserProfileLogin}) with synthetic identities. The tokens of their owners carry the
 * issuer of these identities ({@code <user>_<group>_<realm>}); all other tokens are tokens of the shared test decoder
 * without an identity. The default test configuration has no Keycloak admin client, so every change and every reload
 * of roles at the identity provider answers 503. All test contexts share one database: every profile a test creates is
 * removed afterwards, together with its roles, its blacklist, and its history.
 */
class UserProfilesApiContractIT extends BearerTokenApiTestSupport {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "user-profiles-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/user-profile";
    private static final String REALM = "dcis";
    private static final String ISSUER = ISSUER_PREFIX + REALM;

    private static OpenApiContract contract;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private String run;
    private final List<String> users = new ArrayList<>();
    /** The groups of the tokens of each signed-in user: the roles of the login, so that a token changes no role. */
    private final Map<String, String> groups = new HashMap<>();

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
    void removeCreatedProfiles() {
        // The first request of a token with an identity creates the profile (ADR-056), so the profiles of all these
        // users are removed; first everything that references them, then the profiles.
        List<UUID> ids = new ArrayList<>();
        for (String user : users) {
            ids.addAll(jdbc.queryForList("select id from dcis_user_profile where issuer = ? and subject = ?",
                    UUID.class, ISSUER, "sub-" + user));
        }
        for (UUID id : ids) {
            jdbc.update("delete from dcis_user_profile_blacklist where user_profile_id = ? or blocked_id = ?", id, id);
            jdbc.update("delete from dcis_user_profile_role where user_profile_id = ?", id);
            jdbc.update("delete from history_entry where owner_id = ? or creator_profile_id = ?", id, id);
        }
        for (UUID id : ids) {
            jdbc.update("delete from dcis_user_profile where id = ?", id);
        }
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(
            final B request, final String user, final String group) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_" + group);
    }

    /**
     * A token of the owner of the profile of the user: it carries the issuer of the login. The first request of the
     * token creates the profile (ADR-056); for a signed-in user, the token carries the roles of the login, so that
     * it changes no role.
     */
    private <B extends AbstractMockHttpServletRequestBuilder<B>> B owner(
            final B request, final String user, final String group) {
        if (!users.contains(user)) {
            users.add(user);
        }
        return request.header(HttpHeaders.AUTHORIZATION,
                "Bearer " + user + "_" + groups.getOrDefault(user, group) + "_" + REALM);
    }

    /** Signs a synthetic user in to the web UI, which creates the profile, and returns its id. */
    private String signIn(final String user, final String name, final String... roles) throws Exception {
        users.add(user);
        groups.put(user, String.join("+", java.util.Arrays.stream(roles).map(role -> role.toLowerCase(
                java.util.Locale.ROOT)).toList()));
        login.signIn(new LoginIdentity(ISSUER, "sub-" + user, user, name, user + "@example.invalid",
                Set.of(roles)));
        return JsonPath.read(call(owner(get(BASE + "/me"), user, "handler"), 200).getContentAsString(), "$.id");
    }

    private String user(final String prefix) {
        return prefix + run;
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

    private int version(final String id, final String user) throws Exception {
        return JsonPath.read(call(owner(get(BASE + "/" + id), user, "handler"), 200).getContentAsString(),
                "$.version");
    }

    private void publish(final String id, final String user, final String name, final String... blacklist)
            throws Exception {
        String list = blacklist.length == 0 ? "" : "\"" + String.join("\",\"", blacklist) + "\"";
        call(owner(put(BASE + "/" + id), user, "handler").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"version\":" + version(id, user) + ",\"name\":\"" + name
                        + "\",\"publiclyVisible\":true,\"blacklist\":[" + list + "]}"), 200);
    }

    /**
     * Calls a list request for every page and returns the bodies of all pages. All test contexts share one database,
     * and the list is sorted by name, so the profiles of other tests can push the profiles of this test beyond the
     * first page.
     */
    private List<String> allPages(final IntFunction<MockHttpServletRequestBuilder> request) throws Exception {
        List<String> pages = new ArrayList<>();
        int totalPages = 1;
        for (int page = 0; page < totalPages; page++) {
            String body = call(request.apply(page).queryParam("page", String.valueOf(page))
                    .queryParam("size", "100"), 200).getContentAsString();
            pages.add(body);
            totalPages = JsonPath.read(body, "$.totalPages");
        }
        return pages;
    }

    /** The values of a JSON path over all pages of a list request. */
    private <T> List<T> listed(final IntFunction<MockHttpServletRequestBuilder> request, final String path)
            throws Exception {
        List<T> values = new ArrayList<>();
        for (String page : allPages(request)) {
            List<T> onPage = JsonPath.read(page, path);
            values.addAll(onPage);
        }
        return values;
    }

    private List<String> listedIds(final IntFunction<MockHttpServletRequestBuilder> request) throws Exception {
        return listed(request, "$.content[*].id");
    }

    @Test
    void theSpecificationIsValid() {
        assertThat(contract.problems()).isEmpty();
    }

    @Test
    void anonymousCallersListOnlyActivePublicProfiles() throws Exception {
        String visibleUser = user("visible");
        String hiddenUser = user("hidden");
        String goneUser = user("gone");
        String visible = signIn(visibleUser, "SYN Visible " + run, "HANDLER", "COMMANDER");
        String hidden = signIn(hiddenUser, "SYN Hidden " + run, "HANDLER");
        String gone = signIn(goneUser, "SYN Gone " + run, "HANDLER");
        publish(visible, visibleUser, "SYN Visible " + run);
        publish(gone, goneUser, "SYN Gone " + run);
        call(owner(delete(BASE + "/" + gone), goneUser, "handler"), 204);

        List<String> anonymous = listedIds(page -> get(BASE).accept(MEDIA_TYPE));
        assertThat(anonymous).contains(visible).doesNotContain(hidden, gone);

        // The owner sees the own active profile in addition; JUDGE sees every active profile.
        assertThat(listedIds(page -> owner(get(BASE), hiddenUser, "handler")))
                .contains(visible, hidden).doesNotContain(gone);
        assertThat(listedIds(page -> bearer(get(BASE), user("judge"), "judge")))
                .contains(visible, hidden).doesNotContain(gone);

        // The role filter.
        assertThat(listedIds(page -> get(BASE).queryParam("role", "COMMANDER"))).contains(visible);
        List<List<String>> roles = listed(page -> get(BASE).queryParam("role", "COMMANDER"), "$.content[*].roles");
        assertThat(roles).allSatisfy(names -> assertThat(names).contains("HANDLER", "COMMANDER"));
        assertThat(listedIds(page -> get(BASE).queryParam("role", "JUDGE"))).doesNotContain(visible);
        assertThat(listedIds(page -> get(BASE).queryParam("role", " "))).contains(visible);
    }

    @Test
    void onlyJudgesAndAdminsListDeactivatedProfiles() throws Exception {
        String goneUser = user("gone");
        String gone = signIn(goneUser, "SYN Gone " + run, "HANDLER");
        call(owner(delete(BASE + "/" + gone), goneUser, "handler"), 204);

        call(get(BASE).queryParam("includeDeleted", "true"), 403);
        call(bearer(get(BASE), user("handler"), "handler").queryParam("includeDeleted", "true"), 403);
        // ORGA lists deleted entries of other objects (ADR-007), but not deactivated profiles (ADR-056).
        call(bearer(get(BASE), user("orga"), "orga").queryParam("includeDeleted", "true"), 403);

        for (String role : List.of("judge", "admin")) {
            IntFunction<MockHttpServletRequestBuilder> request =
                    page -> bearer(get(BASE), user(role), role).queryParam("includeDeleted", "true");
            assertThat(listedIds(request)).contains(gone);
            List<Boolean> deleted = listed(request, "$.content[?(@.id == '" + gone + "')].deleted");
            assertThat(deleted).containsExactly(true);
            List<String> deletedAt = listed(request, "$.content[?(@.id == '" + gone + "')].deletedAt");
            assertThat(deletedAt).hasSize(1);
        }
    }

    @Test
    void theFieldsOfADetailDependOnTheCaller() throws Exception {
        String ownerUser = user("owner");
        String blockedUser = user("blocked");
        String blocked = signIn(blockedUser, "SYN Blocked " + run, "HANDLER");
        // Only a profile that the caller may see can be blocked (ADR-056).
        publish(blocked, blockedUser, "SYN Blocked " + run);
        String id = signIn(ownerUser, "SYN Owner " + run, "HANDLER");
        publish(id, ownerUser, "SYN Owner " + run, blocked);

        String anonymous = call(get(BASE + "/" + id).accept(MEDIA_TYPE), 200).getContentAsString();
        String ownView = call(owner(get(BASE + "/" + id), ownerUser, "handler"), 200).getContentAsString();
        String judge = call(bearer(get(BASE + "/" + id), user("judge"), "judge"), 200).getContentAsString();
        String admin = call(bearer(get(BASE + "/" + id), user("admin"), "admin"), 200).getContentAsString();
        String otherUser = call(bearer(get(BASE + "/" + id), user("other"), "handler"), 200).getContentAsString();

        // Everyone who sees the profile reads its public fields.
        for (String view : List.of(anonymous, ownView, judge, admin, otherUser)) {
            assertThat((String) JsonPath.read(view, "$.name")).isEqualTo("SYN Owner " + run);
            assertThat((String) JsonPath.read(view, "$.userName")).isEqualTo(ownerUser);
            assertThat((List<String>) JsonPath.read(view, "$.roles")).containsExactly("HANDLER");
            assertThat((Boolean) JsonPath.read(view, "$.publiclyVisible")).isTrue();
            assertThat((Boolean) JsonPath.read(view, "$.deleted")).isFalse();
        }

        // The contact data: owner and ADMIN only.
        assertThat(anonymous).doesNotContain("email", ownerUser + "@example.invalid");
        assertThat(otherUser).doesNotContain("email");
        assertThat(judge).doesNotContain("email");
        assertThat((String) JsonPath.read(ownView, "$.email")).isEqualTo(ownerUser + "@example.invalid");
        assertThat((String) JsonPath.read(admin, "$.email")).isEqualTo(ownerUser + "@example.invalid");

        // The identity: ADMIN only.
        for (String view : List.of(anonymous, ownView, judge, otherUser)) {
            assertThat(view).doesNotContain("\"issuer\"", "\"subject\"", ISSUER);
        }
        assertThat((String) JsonPath.read(admin, "$.issuer")).isEqualTo(ISSUER);
        assertThat((String) JsonPath.read(admin, "$.subject")).isEqualTo("sub-" + ownerUser);

        // The blacklist: owner, JUDGE, and ADMIN only.
        assertThat(anonymous).doesNotContain("blacklist", blocked);
        assertThat(otherUser).doesNotContain("blacklist", blocked);
        for (String view : List.of(ownView, judge, admin)) {
            assertThat((List<String>) JsonPath.read(view, "$.blacklist[*].id")).containsExactly(blocked);
            assertThat((List<String>) JsonPath.read(view, "$.blacklist[*].name"))
                    .containsExactly("SYN Blocked " + run);
        }
    }

    @Test
    void aHiddenOrDeactivatedProfileIsVisibleToItsOwnerJudgesAndAdminsOnly() throws Exception {
        String hiddenUser = user("hidden");
        String hidden = signIn(hiddenUser, "SYN Hidden " + run, "HANDLER");

        // A profile that the caller may not see answers exactly like a missing one (ADR-056).
        call(get(BASE + "/" + hidden), 404);
        call(bearer(get(BASE + "/" + hidden), user("other"), "handler"), 404);
        call(bearer(get(BASE + "/" + hidden), user("orga"), "orga"), 404);
        call(bearer(get(BASE + "/" + hidden + "/operatives"), user("other"), "handler"), 404);
        call(bearer(get(BASE + "/" + hidden + "/briefings"), user("other"), "commander"), 404);
        call(bearer(get(BASE + "/" + hidden + "/reports"), user("orga2"), "orga"), 404);
        call(owner(get(BASE + "/" + hidden), hiddenUser, "handler"), 200);
        call(bearer(get(BASE + "/" + hidden), user("judge"), "judge"), 200);

        publish(hidden, hiddenUser, "SYN Hidden " + run);
        call(get(BASE + "/" + hidden), 200);
        call(owner(delete(BASE + "/" + hidden), hiddenUser, "handler"), 204);
        call(get(BASE + "/" + hidden), 404);
        String deactivated = call(owner(get(BASE + "/" + hidden), hiddenUser, "handler"), 200).getContentAsString();
        assertThat((Boolean) JsonPath.read(deactivated, "$.deleted")).isTrue();
        assertThat((String) JsonPath.read(deactivated, "$.deletedAt")).isNotBlank();
    }

    @Test
    void unknownProfilesAndMalformedRequests() throws Exception {
        String unknown = UUID.randomUUID().toString();
        call(get(BASE + "/" + unknown), 404);
        MockHttpServletResponse german = call(get(BASE + "/" + unknown).header("Accept-Language", "de"), 404);
        assertThat((String) JsonPath.read(german.getContentAsString(), "$.detail"))
                .isEqualTo("Das Benutzerprofil existiert nicht.");
        call(bearer(put(BASE + "/" + unknown), user("judge"), "judge").contentType(MEDIA_TYPE)
                .content("{\"name\":\"SYN\",\"publiclyVisible\":false}"), 404);
        call(bearer(post(BASE + "/" + unknown + "/restore"), user("judge"), "judge"), 404);
        call(bearer(put(BASE + "/" + unknown + "/roles"), user("admin"), "admin").contentType(MEDIA_TYPE)
                .content("{\"roles\":[\"HANDLER\"]}"), 404);
        call(bearer(post(BASE + "/" + unknown + "/roles/reload"), user("judge"), "judge"), 404);
        call(get(BASE + "/" + unknown + "/history"), 404);
        // Deleting a profile that does not exist behaves as if it succeeded.
        call(bearer(delete(BASE + "/" + unknown), user("handler"), "handler"), 204);

        call(get(BASE).queryParam("role", "player"), 400);
        call(get(BASE).queryParam("page", "-1"), 400);
        call(bearer(get(BASE + "/not-a-uuid"), user("judge"), "judge"), 400);
        call(bearer(put(BASE + "/" + unknown), user("judge"), "judge").contentType(MEDIA_TYPE).content("{"), 400);
    }

    @Test
    void theOwnProfileNeedsATokenAndAProfile() throws Exception {
        call(get(BASE + "/me"), 401);
        // A token without issuer has no identity, so it has no profile.
        call(bearer(get(BASE + "/me"), user("token"), "handler"), 404);
        // The first request of a token with an identity creates the profile, which is not publicly visible
        // (ADR-056); the name is the user name, because the token has no name claim.
        String created = call(owner(get(BASE + "/me"), user("never"), "handler"), 200).getContentAsString();
        assertThat((String) JsonPath.read(created, "$.userName")).isEqualTo(user("never"));
        assertThat((String) JsonPath.read(created, "$.name")).isEqualTo(user("never"));
        assertThat((Boolean) JsonPath.read(created, "$.publiclyVisible")).isFalse();
        assertThat((List<String>) JsonPath.read(created, "$.roles")).containsExactly("HANDLER");

        String ownerUser = user("owner");
        String id = signIn(ownerUser, "SYN Owner " + run, "HANDLER");
        String me = call(owner(get(BASE + "/me"), ownerUser, "handler"), 200).getContentAsString();
        assertThat((String) JsonPath.read(me, "$.id")).isEqualTo(id);
        assertThat((String) JsonPath.read(me, "$.email")).isEqualTo(ownerUser + "@example.invalid");
        assertThat((List<String>) JsonPath.read(me, "$.blacklist")).isEmpty();
        // The user name decides nothing: a token of the same user name without the identity owns nothing.
        assertThat(call(bearer(get(BASE + "/" + id), ownerUser, "judge"), 200).getContentAsString())
                .doesNotContain("email");
    }

    @Test
    void theOwnerJudgesAndAdminsChangeAProfile() throws Exception {
        String ownerUser = user("owner");
        String blockedUser = user("blocked");
        String blocked = signIn(blockedUser, "SYN Blocked " + run, "HANDLER");
        // Only a profile that the caller may see can be blocked (ADR-056).
        publish(blocked, blockedUser, "SYN Blocked " + run);
        String id = signIn(ownerUser, "SYN Owner " + run, "HANDLER");
        int version = version(id, ownerUser);

        String changed = call(owner(put(BASE + "/" + id), ownerUser, "handler").contentType(MEDIA_TYPE)
                .accept(MEDIA_TYPE).content("{\"version\":" + version + ",\"name\":\"SYN Renamed " + run
                        + "\",\"publiclyVisible\":true,\"blacklist\":[\"" + blocked
                        + "\"],\"historyEntry\":\"Synthetic rename\"}"), 200).getContentAsString();
        assertThat((String) JsonPath.read(changed, "$.name")).isEqualTo("SYN Renamed " + run);
        assertThat((Boolean) JsonPath.read(changed, "$.publiclyVisible")).isTrue();
        assertThat((List<String>) JsonPath.read(changed, "$.blacklist[*].id")).containsExactly(blocked);
        assertThat((Integer) JsonPath.read(changed, "$.version")).isGreaterThan(version);
        assertThat(call(owner(get(BASE + "/" + id + "/history"), ownerUser, "handler"), 200).getContentAsString())
                .contains("Synthetic rename");

        // An outdated version is a concurrent change.
        MockHttpServletResponse conflict = call(owner(put(BASE + "/" + id), ownerUser, "handler")
                .contentType(MEDIA_TYPE).header("Accept-Language", "en-GB")
                .content("{\"version\":" + version + ",\"name\":\"SYN Stale\",\"publiclyVisible\":true}"), 409);
        assertThat((String) JsonPath.read(conflict.getContentAsString(), "$.title")).isEqualTo("Changed concurrently");

        // JUDGE and ADMIN manage every profile; without a version the check is skipped, and no blacklist clears it.
        for (String role : List.of("judge", "admin")) {
            String managed = call(bearer(put(BASE + "/" + id), user(role), role).contentType(MEDIA_TYPE)
                    .content("{\"name\":\"SYN By " + role + "\"}"), 200).getContentAsString();
            assertThat((String) JsonPath.read(managed, "$.name")).isEqualTo("SYN By " + role);
            assertThat((Boolean) JsonPath.read(managed, "$.publiclyVisible")).isFalse();
            assertThat((List<String>) JsonPath.read(managed, "$.blacklist")).isEmpty();
        }

        // ORGA has no rights on the profiles of other users, and neither has another handler; they do not even see
        // the private profile, so it answers like a missing one.
        for (String role : List.of("orga", "handler")) {
            call(bearer(put(BASE + "/" + id), user("other" + role), role).contentType(MEDIA_TYPE)
                    .content("{\"name\":\"SYN Foreign\",\"publiclyVisible\":true}"), 404);
        }
        call(put(BASE + "/" + id).contentType(MEDIA_TYPE).content("{\"name\":\"SYN Anonymous\"}"), 401);
    }

    @Test
    void ruleViolationsAreUnprocessableAndLocalized() throws Exception {
        String ownerUser = user("owner");
        String id = signIn(ownerUser, "SYN Owner " + run, "HANDLER");
        String unknown = UUID.randomUUID().toString();

        MockHttpServletResponse response = call(owner(put(BASE + "/" + id), ownerUser, "handler")
                .contentType(MEDIA_TYPE).header("Accept-Language", "de")
                .content("{\"name\":\" \",\"publiclyVisible\":true,\"blacklist\":[\"" + id + "\",\"" + unknown
                        + "\"]}"), 422);
        String body = response.getContentAsString();
        assertThat((String) JsonPath.read(body, "$.title")).isEqualTo("Ungültiges Benutzerprofil");
        assertThat((List<String>) JsonPath.read(body, "$.violations[*].code")).containsExactlyInAnyOrder(
                "violation.required", "violation.blacklist-self", "violation.unknown-user");
        assertThat((List<String>) JsonPath.read(body, "$.violations[?(@.code == 'violation.blacklist-self')].message"))
                .containsExactly("Sperrliste darf nicht das Profil selbst enthalten.");
        assertThat((List<String>) JsonPath.read(body, "$.violations[?(@.code == 'violation.unknown-user')].message"))
                .containsExactly("Sperrliste enthält " + unknown + ", aber das ist kein bekanntes Benutzerprofil.");
    }

    @Test
    void onlyAdminsChangeRolesAndTheIdentityProviderMustAnswer() throws Exception {
        String handlerUser = user("handler");
        String handler = signIn(handlerUser, "SYN Handler " + run, "HANDLER");
        String roles = "{\"roles\":[\"HANDLER\",\"COMMANDER\"]}";

        // A judge sees the profile but sets no role (403); the others do not see the hidden profile (404).
        call(bearer(put(BASE + "/" + handler + "/roles"), user("xjudge"), "judge").contentType(MEDIA_TYPE)
                .content(roles), 403);
        for (String role : List.of("orga", "handler", "commander")) {
            call(bearer(put(BASE + "/" + handler + "/roles"), user("x" + role), role).contentType(MEDIA_TYPE)
                    .content(roles), 404);
        }
        // The owner may grant COMMANDER, and never ORGA; the test configuration has no admin client (503).
        call(owner(put(BASE + "/" + handler + "/roles"), handlerUser, "handler").contentType(MEDIA_TYPE)
                .content("{\"roles\":[\"HANDLER\",\"ORGA\"]}"), 403);
        call(owner(put(BASE + "/" + handler + "/roles"), handlerUser, "handler").contentType(MEDIA_TYPE)
                .content(roles), 503);

        // Without a change, the identity provider is not asked.
        String unchanged = call(bearer(put(BASE + "/" + handler + "/roles"), user("x"), "admin")
                .contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"version\":" + version(handler, handlerUser) + ",\"roles\":[\"HANDLER\"]}"), 200)
                .getContentAsString();
        assertThat((List<String>) JsonPath.read(unchanged, "$.roles")).containsExactly("HANDLER");
        assertThat((String) JsonPath.read(unchanged, "$.issuer")).isEqualTo(ISSUER);

        // The test configuration has no Keycloak admin client: the change fails and nothing changes.
        MockHttpServletResponse unavailable = call(bearer(put(BASE + "/" + handler + "/roles"), user("x"), "admin")
                .contentType(MEDIA_TYPE).header("Accept-Language", "en-GB").content(roles), 503);
        assertThat((String) JsonPath.read(unavailable.getContentAsString(), "$.title"))
                .isEqualTo("Identity provider unavailable");
        assertThat((List<String>) JsonPath.read(call(bearer(get(BASE + "/" + handler), user("x"), "admin"), 200)
                .getContentAsString(), "$.roles")).containsExactly("HANDLER");
    }

    @Test
    void roleChangesMayRemoveHandlerButKeepTheOwnAdminRole() throws Exception {
        String handlerUser = user("handler");
        String adminUser = user("admin");
        String handler = signIn(handlerUser, "SYN Handler " + run, "HANDLER");
        String admin = signIn(adminUser, "SYN Admin " + run, "HANDLER", "ADMIN");

        // HANDLER is no fixed role: removing it reaches the identity provider, which the test configuration lacks.
        call(bearer(put(BASE + "/" + handler + "/roles"), user("x"), "admin").contentType(MEDIA_TYPE)
                .header("Accept-Language", "en-GB").content("{\"roles\":[\"COMMANDER\"]}"), 503);
        MockHttpServletResponse missing = call(bearer(put(BASE + "/" + handler + "/roles"), user("x"), "admin")
                .contentType(MEDIA_TYPE).content("{}"), 422);
        assertThat((List<String>) JsonPath.read(missing.getContentAsString(), "$.violations[*].code"))
                .containsExactly("violation.required");

        MockHttpServletResponse own = call(owner(put(BASE + "/" + admin + "/roles"), adminUser, "admin")
                .contentType(MEDIA_TYPE).content("{\"roles\":[\"HANDLER\"]}"), 422);
        assertThat((List<String>) JsonPath.read(own.getContentAsString(), "$.violations[*].code"))
                .containsExactly("violation.own-admin-role");

        call(bearer(put(BASE + "/" + handler + "/roles"), user("x"), "admin").contentType(MEDIA_TYPE)
                .content("{\"version\":" + (version(handler, handlerUser) + 1) + ",\"roles\":[\"HANDLER\"]}"), 409);
        call(bearer(put(BASE + "/" + handler + "/roles"), user("x"), "admin").contentType(MEDIA_TYPE)
                .content("{\"roles\":[\"HANDLER\",\"PLAYER\"]}"), 400);
    }

    @Test
    void judgesAndAdminsReloadRolesFromTheIdentityProvider() throws Exception {
        String handlerUser = user("handler");
        String handler = signIn(handlerUser, "SYN Handler " + run, "HANDLER");

        for (String role : List.of("orga", "handler", "commander")) {
            call(bearer(post(BASE + "/" + handler + "/roles/reload"), user("x" + role), role), 403);
        }
        call(owner(post(BASE + "/" + handler + "/roles/reload"), handlerUser, "handler"), 403);
        for (String role : List.of("judge", "admin")) {
            MockHttpServletResponse unavailable = call(bearer(post(BASE + "/" + handler + "/roles/reload"),
                    user("x" + role), role).header("Accept-Language", "de"), 503);
            assertThat((String) JsonPath.read(unavailable.getContentAsString(), "$.title"))
                    .isEqualTo("Identitätsanbieter nicht erreichbar");
        }
    }

    @Test
    void ownersJudgesAndAdminsDeactivateAndRestoreProfiles() throws Exception {
        String ownerUser = user("owner");
        String id = signIn(ownerUser, "SYN Owner " + run, "HANDLER");

        // A private profile is hidden from them: the deletion answers like one of a missing profile and changes nothing.
        call(bearer(delete(BASE + "/" + id), user("orga"), "orga"), 204);
        call(bearer(delete(BASE + "/" + id), user("other"), "handler"), 204);
        assertThat((Boolean) JsonPath.read(call(owner(get(BASE + "/" + id), ownerUser, "handler"), 200)
                .getContentAsString(), "$.deleted")).isFalse();
        call(delete(BASE + "/" + id), 401);

        for (String role : List.of("judge", "admin")) {
            call(bearer(delete(BASE + "/" + id), user(role), role), 204);
            // Deleting a deactivated profile again changes nothing.
            call(bearer(delete(BASE + "/" + id), user(role), role), 204);
            call(bearer(post(BASE + "/" + id + "/restore"), user("orga"), "orga"), 404);
            String restored = call(bearer(post(BASE + "/" + id + "/restore"), user(role), role), 200)
                    .getContentAsString();
            assertThat((Boolean) JsonPath.read(restored, "$.deleted")).isFalse();
        }

        call(owner(delete(BASE + "/" + id), ownerUser, "handler"), 204);
        String restored = call(owner(post(BASE + "/" + id + "/restore"), ownerUser, "handler"), 200)
                .getContentAsString();
        assertThat((Boolean) JsonPath.read(restored, "$.deleted")).isFalse();
        assertThat(restored).doesNotContain("deletedAt");
        // Restoring an active profile changes nothing.
        call(owner(post(BASE + "/" + id + "/restore"), ownerUser, "handler"), 200);

        String history = call(owner(get(BASE + "/" + id + "/history"), ownerUser, "handler")
                .queryParam("size", "100"), 200).getContentAsString();
        assertThat((List<String>) JsonPath.read(history, "$.content[*].data")).contains(
                "Created user profile", "Deleted user profile", "Restored user profile");
    }

    @Test
    void theHistoryFollowsTheVisibilityOfTheProfileAndOfItsEntries() throws Exception {
        String ownerUser = user("owner");
        String id = signIn(ownerUser, "SYN Owner " + run, "HANDLER");
        String history = BASE + "/" + id + "/history";

        // A profile that is not public hides its history as well, like a missing one.
        call(get(history), 404);
        call(bearer(post(history), user("other"), "handler").contentType(MEDIA_TYPE)
                .content("{\"type\":\"public\",\"data\":\"SYN foreign note\"}"), 404);
        publish(id, ownerUser, "SYN Owner " + run);

        String note = call(owner(post(history), ownerUser, "handler").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"type\":\"private\",\"data\":\"SYN private note\"}"), 201).getContentAsString();
        assertThat((String) JsonPath.read(note, "$.type")).isEqualTo("private");
        // The creator is the user profile of the owner (ADR-056).
        assertThat((String) JsonPath.read(note, "$.creator")).isEqualTo(id);
        // A manual entry names its creator, so the judge writes it with a token of an identity (ADR-053, ADR-056).
        call(owner(post(history), user("judge"), "judge").contentType(MEDIA_TYPE)
                .content("{\"type\":\"secret\",\"data\":\"SYN secret note\"}"), 201);
        call(owner(post(history), ownerUser, "handler").contentType(MEDIA_TYPE)
                .content("{\"type\":\"secret\",\"data\":\"SYN hidden note\"}"), 403);
        call(owner(post(history), ownerUser, "handler").contentType(MEDIA_TYPE)
                .content("{\"type\":\"public\",\"data\":\" \"}"), 422);
        call(owner(post(history), ownerUser, "handler").contentType(MEDIA_TYPE)
                .content("{\"type\":\"unknown\",\"data\":\"SYN\"}"), 400);
        call(post(history).contentType(MEDIA_TYPE).content("{\"type\":\"public\",\"data\":\"SYN\"}"), 401);

        String anonymous = call(get(history).queryParam("size", "100"), 200).getContentAsString();
        String own = call(owner(get(history), ownerUser, "handler").queryParam("size", "100"), 200)
                .getContentAsString();
        String judge = call(bearer(get(history), user("judge"), "judge").queryParam("size", "100"), 200)
                .getContentAsString();
        assertThat(anonymous).doesNotContain("SYN private note", "SYN secret note", "creator");
        assertThat(own).contains("SYN private note").doesNotContain("SYN secret note");
        assertThat(judge).contains("SYN private note", "SYN secret note");
        assertThat((List<String>) JsonPath.read(own, "$.content[*].creator")).contains(id);
        assertThat((List<String>) JsonPath.read(own, "$.content[*].creatorName")).contains("SYN Owner " + run);

        List<String> privateOnly = JsonPath.read(call(owner(get(history), ownerUser, "handler")
                .queryParam("type", "private"), 200).getContentAsString(), "$.content[*].data");
        assertThat(privateOnly).containsExactly("SYN private note");
        call(get(history).queryParam("includeDeleted", "true"), 403);
        call(bearer(get(history), user("orga"), "orga").queryParam("includeDeleted", "true"), 200);
    }

    @Test
    void aBlacklistNeverRevealsAProfileTheCallerMayNotSee() throws Exception {
        String ownerUser = user("owner");
        String secretUser = user("secret");
        String laterUser = user("later");
        String id = signIn(ownerUser, "SYN Owner " + run, "HANDLER");
        String secret = signIn(secretUser, "SYN Secret " + run, "HANDLER");
        String later = signIn(laterUser, "SYN Later " + run, "HANDLER");

        // A profile the caller may not see is rejected like an unknown one, and its name never appears.
        String rejected = call(owner(put(BASE + "/" + id), ownerUser, "handler").contentType(MEDIA_TYPE)
                .content("{\"name\":\"SYN Owner\",\"publiclyVisible\":true,\"blacklist\":[\"" + secret + "\"]}"),
                422).getContentAsString();
        assertThat((List<String>) JsonPath.read(rejected, "$.violations[*].code"))
                .containsExactly("violation.unknown-user");
        assertThat(rejected).doesNotContain("SYN Secret", secretUser);

        // A profile that was visible when it was blocked keeps its place, but loses its name once it is hidden.
        publish(later, laterUser, "SYN Later " + run);
        call(owner(put(BASE + "/" + id), ownerUser, "handler").contentType(MEDIA_TYPE)
                .content("{\"name\":\"SYN Owner\",\"publiclyVisible\":true,\"blacklist\":[\"" + later + "\"]}"), 200);
        call(owner(put(BASE + "/" + later), laterUser, "handler").contentType(MEDIA_TYPE)
                .content("{\"name\":\"SYN Later " + run + "\",\"publiclyVisible\":false}"), 200);
        String detail = call(owner(get(BASE + "/" + id), ownerUser, "handler"), 200).getContentAsString();
        assertThat((List<String>) JsonPath.read(detail, "$.blacklist[*].id")).containsExactly(later);
        assertThat(detail).doesNotContain("SYN Later");
        assertThat((List<String>) JsonPath.read(call(bearer(get(BASE + "/" + id), user("judge"), "judge"), 200)
                .getContentAsString(), "$.blacklist[*].name")).containsExactly("SYN Later " + run);
        // The hidden profile stays on the blacklist when the owner saves it again.
        call(owner(put(BASE + "/" + id), ownerUser, "handler").contentType(MEDIA_TYPE)
                .content("{\"name\":\"SYN Owner\",\"publiclyVisible\":true,\"blacklist\":[\"" + later + "\"]}"), 200);
    }

    @Test
    void aTokenWithTheSameUserNameButAnotherIdentityReadsNoPrivateEntries() throws Exception {
        String ownerUser = user("owner");
        String id = signIn(ownerUser, "SYN Owner " + run, "HANDLER");
        publish(id, ownerUser, "SYN Owner " + run);
        String history = BASE + "/" + id + "/history";
        // A judge writes the private entry, so that nobody reads it as its creator; a manual entry names its
        // creator, so the judge has a token with an identity (ADR-053, ADR-056).
        call(owner(post(history), user("judge"), "judge").contentType(MEDIA_TYPE)
                .content("{\"type\":\"private\",\"data\":\"SYN judge note\"}"), 201);

        assertThat(call(owner(get(history), ownerUser, "handler"), 200).getContentAsString())
                .contains("SYN judge note");
        // Same preferred_username, another identity: once without issuer, once with the issuer of another realm.
        assertThat(call(bearer(get(history), ownerUser, "handler"), 200).getContentAsString())
                .doesNotContain("SYN judge note");
        assertThat(call(bearer(get(BASE + "/" + id), ownerUser, "handler"), 200).getContentAsString())
                .doesNotContain("email", "blacklist");
        // A token of another realm would create a second profile with the user name of the owner: the user name is
        // taken, so the request is refused with 401 and reads nothing (ADR-056). The contracts document no 401 for
        // public reads, so these answers are checked without the contract.
        for (String path : List.of(history, BASE + "/" + id)) {
            MockHttpServletResponse refused = mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION,
                    "Bearer " + ownerUser + "_handler_other")).andReturn().getResponse();
            assertThat(refused.getStatus()).as(path).isEqualTo(401);
            assertThat(refused.getContentAsString()).doesNotContain("SYN judge note", "email", "blacklist");
        }
    }
}
