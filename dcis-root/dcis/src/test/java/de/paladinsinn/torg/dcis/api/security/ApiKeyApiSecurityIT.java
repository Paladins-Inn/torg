/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.dcis.api.BearerTokenApiTestSupport;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.domain.model.ApiKeySecret;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Requests to the REST API with API keys (ADR-061): a valid key works with the permissions of the user of its profile
 * and is refused where the user is refused; expired, revoked, wrong, and malformed keys, keys of deactivated profiles,
 * keys whose roles cannot be checked, and requests with two credentials answer 401; bearer tokens keep working; and a
 * key request creates no HTTP session. The default test configuration has no Keycloak admin client, so a key works only
 * while the role check of its profile is recent; the tests set it. All users are synthetic; every profile a test
 * creates is removed afterwards with everything that references it.
 */
class ApiKeyApiSecurityIT extends BearerTokenApiTestSupport {
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String HEADER = ApiKeyAuthenticationFilter.HEADER;
    private static final String ISSUER = ISSUER_PREFIX + "api-keys";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private ApiKeyCommand keys;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private String run;
    private final List<UUID> profiles = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void removeCreatedProfiles() {
        for (UUID id : profiles) {
            List<UUID> operatives = jdbc.queryForList("select id from dcis_operative where owner_profile_id = ?",
                    UUID.class, id);
            for (UUID operative : operatives) {
                jdbc.update("delete from history_entry where owner_id = ?", operative);
            }
            jdbc.update("delete from dcis_operative where owner_profile_id = ?", id);
            jdbc.update("delete from dcis_user_profile_role where user_profile_id = ?", id);
            jdbc.update("delete from history_entry where owner_id = ? or creator_profile_id = ?", id, id);
            jdbc.update("delete from dcis_user_profile where id = ?", id);
        }
    }

    /** Signs a synthetic user in to the web UI (which creates the profile) and marks its roles as checked now. */
    private UUID profile(final String user, final String... roles) {
        UUID id = login.signIn(new LoginIdentity(ISSUER, "sub-" + user, user, "SYN " + user, null, Set.of(roles)))
                .profileId();
        profiles.add(id);
        jdbc.update("update dcis_user_profile set roles_verified = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC), id);
        return id;
    }

    /** A key with all roles of the profile, valid for 30 days. */
    private String key(final UUID profile, final String user) {
        Set<UserRole> roles = UserRole.allOf(jdbc.queryForList(
                "select role from dcis_user_profile_role where user_profile_id = ?", String.class, profile));
        return key(profile, user, roles);
    }

    private String key(final UUID profile, final String user, final Set<UserRole> roles) {
        return keys.create(profile, new ApiKeyDetails("SYN key of " + user, roles,
                OffsetDateTime.now(ZoneOffset.UTC).plusDays(30)), new OperativeCaller(user, Set.of(), profile))
                .secret();
    }

    private MockHttpServletResponse call(final MockHttpServletRequestBuilder request, final String key)
            throws Exception {
        return mvc.perform(request.header(HEADER, key).accept(MEDIA_TYPE)).andReturn().getResponse();
    }

    @Test
    void aValidKeyWorksWithThePermissionsOfItsProfile() throws Exception {
        String user = "keyhandler" + run;
        UUID profile = profile(user, "HANDLER");
        String key = key(profile, user);

        MockHttpServletResponse own = call(get("/api/user-profile/me"), key);
        assertThat(own.getStatus()).isEqualTo(200);
        assertThat((String) JsonPath.read(own.getContentAsString(), "$.id")).isEqualTo(profile.toString());

        // The handler creates an operative of the own profile, as with the login.
        MockHttpServletResponse created = call(post("/api/operative").contentType(MEDIA_TYPE)
                .content("{\"name\":\"Op-" + run + "\",\"cosm\":\"core-earth\"}"), key);
        assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
        assertThat((String) JsonPath.read(created.getContentAsString(), "$.owner")).isEqualTo(profile.toString());

        // The last use is recorded.
        assertThat(jdbc.queryForObject("select count(*) from dcis_api_key where owner_profile_id = ?"
                + " and last_used is not null", Integer.class, profile)).isEqualTo(1);
    }

    @Test
    void aKeyIsRefusedWhereItsUserIsRefused() throws Exception {
        String handler = "keyplain" + run;
        String handlerKey = key(profile(handler, "HANDLER"), handler);
        String orga = "keyorga" + run;
        String orgaKey = key(profile(orga, "ORGA"), orga);

        // Factions: only ORGA and ADMIN write.
        assertThat(call(post("/api/faction").contentType(MEDIA_TYPE).content("{}"), handlerKey).getStatus())
                .isEqualTo(403);
        // Missions: a handler reads published missions but creates none; an orga passes the check of the role and
        // fails only at the invalid body.
        assertThat(call(get("/api/mission"), handlerKey).getStatus()).isEqualTo(200);
        assertThat(call(post("/api/mission").contentType(MEDIA_TYPE).content("{\"name\":\"\",\"factions\":[]}"),
                handlerKey).getStatus()).isEqualTo(403);
        assertThat(call(post("/api/mission").contentType(MEDIA_TYPE).content("{\"name\":\"\",\"factions\":[]}"),
                orgaKey).getStatus()).isEqualTo(422);
    }

    @Test
    void expiredRevokedAndForeignStateKeysAreRefused() throws Exception {
        String user = "keystate" + run;
        UUID profile = profile(user, "HANDLER");
        String expired = key(profile, user);
        String revoked = key(profile, user);
        jdbc.update("update dcis_api_key set expires = ? where prefix = ?",
                OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1), expired.substring(0, 13));
        UUID revokedId = jdbc.queryForObject("select id from dcis_api_key where prefix = ?", UUID.class,
                revoked.substring(0, 13));
        keys.revoke(profile, revokedId, new OperativeCaller(user, Set.of(), profile));

        assertThat(call(get("/api/user-profile/me"), expired).getStatus()).isEqualTo(401);
        assertThat(call(get("/api/user-profile/me"), revoked).getStatus()).isEqualTo(401);
        // Even a public read is refused with a refused key.
        MockHttpServletResponse publicRead = call(get("/api/operative"), revoked);
        assertThat(publicRead.getStatus()).isEqualTo(401);
        assertThat(publicRead.getHeader(HttpHeaders.WWW_AUTHENTICATE)).startsWith("ApiKey");
    }

    @Test
    void theKeyOfADeactivatedProfileOrWithoutARecentRoleCheckIsRefused() throws Exception {
        String user = "keydeact" + run;
        UUID profile = profile(user, "HANDLER");
        String key = key(profile, user);
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(200);

        // Without an admin client, a stale role check cannot be repeated: the key fails closed.
        jdbc.update("update dcis_user_profile set roles_verified = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC).minusHours(1), profile);
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(401);

        jdbc.update("update dcis_user_profile set roles_verified = ?, deleted = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC), OffsetDateTime.now(ZoneOffset.UTC), profile);
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(401);
    }

    @Test
    void wrongAndMalformedKeysAreRefused() throws Exception {
        String user = "keywrong" + run;
        String key = key(profile(user, "HANDLER"), user);
        String wrong = key.substring(0, 14) + (key.charAt(14) == 'A' ? 'B' : 'A') + key.substring(15);

        assertThat(call(get("/api/user-profile/me"), wrong).getStatus()).isEqualTo(401);
        assertThat(call(get("/api/user-profile/me"), "not-a-key").getStatus()).isEqualTo(401);
        assertThat(call(get("/api/user-profile/me"), "").getStatus()).isEqualTo(401);
    }

    @Test
    void bearerTokensKeepWorkingAndTwoCredentialsAreRefused() throws Exception {
        String user = "keybearer" + run;
        String key = key(profile(user, "HANDLER"), user);

        MockHttpServletResponse bearer = mvc.perform(get("/api/user-profile/me").accept(MEDIA_TYPE)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_handler_api-keys")).andReturn().getResponse();
        assertThat(bearer.getStatus()).isEqualTo(200);

        MockHttpServletResponse both = mvc.perform(get("/api/user-profile/me").accept(MEDIA_TYPE).header(HEADER, key)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_handler_api-keys")).andReturn().getResponse();
        assertThat(both.getStatus()).isEqualTo(401);
    }

    @Test
    void aKeyRequestCreatesNoSession() throws Exception {
        String user = "keysession" + run;
        String key = key(profile(user, "HANDLER"), user);

        MvcResult result = mvc.perform(get("/api/user-profile/me").header(HEADER, key).accept(MEDIA_TYPE))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    }

    @Test
    void aKeyUsesOnlyItsOwnRolesThatTheOwnerStillHolds() throws Exception {
        String orga = "keyroles" + run;
        UUID profile = profile(orga, "ORGA");
        String handlerOnly = key(profile, orga, Set.of(UserRole.HANDLER));
        String withOrga = key(profile, orga, Set.of(UserRole.HANDLER, UserRole.ORGA));
        String body = "{\"name\":\"\",\"factions\":[]}";

        // The key without ORGA cannot create missions although its owner can.
        assertThat(call(post("/api/mission").contentType(MEDIA_TYPE).content(body), handlerOnly).getStatus())
                .isEqualTo(403);
        assertThat(call(post("/api/mission").contentType(MEDIA_TYPE).content(body), withOrga).getStatus())
                .isEqualTo(422);

        // The owner loses ORGA (checked just now): the key keeps the role, but the request no longer uses it.
        jdbc.update("delete from dcis_user_profile_role where user_profile_id = ? and role = 'ORGA'", profile);
        jdbc.update("update dcis_user_profile set roles_verified = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC), profile);
        assertThat(call(post("/api/mission").contentType(MEDIA_TYPE).content(body), withOrga).getStatus())
                .isEqualTo(403);
    }

    @Test
    void aKeyAboveItsRateLimitAnswers429() throws Exception {
        String user = "keyrate" + run;
        UUID profile = profile(user, "HANDLER");
        String key = key(profile, user);
        jdbc.update("update dcis_api_key set rate_limit = 1 where owner_profile_id = ?", profile);

        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(200);
        MockHttpServletResponse limited = call(get("/api/user-profile/me"), key);
        assertThat(limited.getStatus()).isEqualTo(429);
        assertThat(Long.parseLong(limited.getHeader(HttpHeaders.RETRY_AFTER))).isBetween(1L, 60L);
    }

    @Test
    void theStoredDigestIsKeyedAndAPlainHashOfTheFirstVersionStillWorks() throws Exception {
        String user = "keydigest" + run;
        UUID profile = profile(user, "HANDLER");
        String key = key(profile, user);
        ApiKeySecret secret = new ApiKeySecret(key);

        // The configured test key of the field encryption computes the digest; the table names its id.
        assertThat(jdbc.queryForObject("select digest_key_id from dcis_api_key where prefix = ?", String.class,
                secret.prefix())).isEqualTo("test");
        assertThat(jdbc.queryForObject("select count(*) from dcis_api_key where secret_hash = ?", Integer.class,
                secret.hash())).isZero();

        jdbc.update("update dcis_api_key set secret_hash = ?, digest_key_id = null where prefix = ?",
                secret.hash(), secret.prefix());
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(200);
        jdbc.update("update dcis_api_key set digest_key_id = 'retired' where prefix = ?", secret.prefix());
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(401);
    }

    @Test
    void theWebUiDoesNotAcceptKeys() throws Exception {
        String user = "keyweb" + run;
        String key = key(profile(user, "HANDLER"), user);

        // The page needs a login; the key of the REST API is no login of the UI.
        MockHttpServletResponse page = mvc.perform(get("/operative/new").header(HEADER, key)).andReturn()
                .getResponse();
        assertThat(page.getStatus()).isEqualTo(303);
    }
}
