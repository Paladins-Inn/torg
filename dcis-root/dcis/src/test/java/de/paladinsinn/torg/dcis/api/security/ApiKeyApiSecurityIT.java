/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilter;
import de.paladinsinn.torg.dcis.api.BearerTokenApiTestSupport;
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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Requests to the REST API with the API keys of the shared user profiles of torg-security (ADR-061, ADR-064): a valid
 * key works with the permissions of the user of its profile and is refused where the user is refused; expired, revoked,
 * wrong, and malformed keys, keys of deactivated profiles, keys whose roles cannot be checked, keys of the first
 * version (plain hash without key id), and requests with two credentials answer 401; bearer tokens keep working; and a
 * key request creates no HTTP session. The default test configuration has no Keycloak client, so a key works only
 * while the role check of its profile is recent; the tests set it. All users are synthetic; every profile a test
 * creates is removed afterwards with everything that references it.
 */
class ApiKeyApiSecurityIT extends BearerTokenApiTestSupport {
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String HEADER = ApiKeyAuthenticationFilter.HEADER;
    private static final String ISSUER = ISSUER_PREFIX + "api-keys";
    /** The prefix of a key: the marker {@code dcis_} and the identifier of eight hex digits (ADR-061). */
    private static final int PREFIX_LENGTH = 13;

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
            jdbc.update("delete from history_entry where owner_id = ? or creator_profile_id = ?", id, id);
            // The roles, the history, and the API keys of the shared profile go with it (ON DELETE CASCADE).
            jdbc.update("delete from torg_user_profile where id = ?", id);
        }
    }

    /** Signs a synthetic user in to the web UI (which creates the profile) and marks its roles as checked now. */
    private UUID profile(final String user, final String... roles) {
        UUID id = login.signIn(new LoginIdentity(ISSUER, "sub-" + user, user, "SYN " + user, null, Set.of(roles),
                null)).profileId();
        profiles.add(id);
        jdbc.update("update torg_user_profile set roles_verified = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC), id);
        return id;
    }

    /** A key with all roles of the profile, valid for 30 days. */
    private String key(final UUID profile, final String user) {
        Set<String> roles = Set.copyOf(jdbc.queryForList(
                "select role from torg_user_profile_role where user_profile_id = ?", String.class, profile));
        return key(profile, user, roles);
    }

    private String key(final UUID profile, final String user, final Set<String> roles) {
        return keys.create(profile, new ApiKeyDetails("SYN key of " + user, roles,
                Instant.now().plus(30, ChronoUnit.DAYS)), owner(profile, user)).secret();
    }

    private static SecurityCaller owner(final UUID profile, final String user) {
        return new SecurityCaller(profile, ISSUER, "sub-" + user, Set.of());
    }

    private MockHttpServletResponse call(final MockHttpServletRequestBuilder request, final String key)
            throws Exception {
        return mvc.perform(request.header(HEADER, key).accept(MEDIA_TYPE)).andReturn().getResponse();
    }

    @Test
    void aValidKeyWorksWithThePermissionsOfItsProfile() throws Exception {
        String user = "keyhandler" + run;
        UUID profile = profile(user, "handler");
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
        assertThat(jdbc.queryForObject("select count(*) from torg_api_key where owner_profile_id = ?"
                + " and last_used is not null", Integer.class, profile)).isEqualTo(1);
    }

    @Test
    void aKeyIsRefusedWhereItsUserIsRefused() throws Exception {
        String handler = "keyplain" + run;
        String handlerKey = key(profile(handler, "handler"), handler);
        String orga = "keyorga" + run;
        String orgaKey = key(profile(orga, "orga"), orga);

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
        UUID profile = profile(user, "handler");
        String expired = key(profile, user);
        String revoked = key(profile, user);
        jdbc.update("update torg_api_key set expires = ? where prefix = ?",
                OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1), expired.substring(0, PREFIX_LENGTH));
        UUID revokedId = jdbc.queryForObject("select id from torg_api_key where prefix = ?", UUID.class,
                revoked.substring(0, PREFIX_LENGTH));
        keys.revoke(profile, revokedId, owner(profile, user));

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
        UUID profile = profile(user, "handler");
        String key = key(profile, user);
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(200);

        // Without an admin client, a stale role check cannot be repeated: the key fails closed.
        jdbc.update("update torg_user_profile set roles_verified = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC).minusHours(1), profile);
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(401);

        jdbc.update("update torg_user_profile set roles_verified = ?, closed_at = ?, purge_after = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC), OffsetDateTime.now(ZoneOffset.UTC),
                OffsetDateTime.now(ZoneOffset.UTC).plusYears(3), profile);
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(401);
    }

    @Test
    void wrongAndMalformedKeysAreRefused() throws Exception {
        String user = "keywrong" + run;
        String key = key(profile(user, "handler"), user);
        String wrong = key.substring(0, 14) + (key.charAt(14) == 'A' ? 'B' : 'A') + key.substring(15);

        assertThat(call(get("/api/user-profile/me"), wrong).getStatus()).isEqualTo(401);
        assertThat(call(get("/api/user-profile/me"), "not-a-key").getStatus()).isEqualTo(401);
        assertThat(call(get("/api/user-profile/me"), "").getStatus()).isEqualTo(401);
    }

    @Test
    void bearerTokensKeepWorkingAndTwoCredentialsAreRefused() throws Exception {
        String user = "keybearer" + run;
        String key = key(profile(user, "handler"), user);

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
        String key = key(profile(user, "handler"), user);

        MvcResult result = mvc.perform(get("/api/user-profile/me").header(HEADER, key).accept(MEDIA_TYPE))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    }

    @Test
    void aKeyUsesOnlyItsOwnRolesThatTheOwnerStillHolds() throws Exception {
        String orga = "keyroles" + run;
        UUID profile = profile(orga, "orga");
        String handlerOnly = key(profile, orga, Set.of("handler"));
        String withOrga = key(profile, orga, Set.of("handler", "orga"));
        String body = "{\"name\":\"\",\"factions\":[]}";

        // The key without ORGA cannot create missions although its owner can.
        assertThat(call(post("/api/mission").contentType(MEDIA_TYPE).content(body), handlerOnly).getStatus())
                .isEqualTo(403);
        assertThat(call(post("/api/mission").contentType(MEDIA_TYPE).content(body), withOrga).getStatus())
                .isEqualTo(422);

        // The owner loses ORGA (checked just now): the key keeps the role, but the request no longer uses it.
        jdbc.update("delete from torg_user_profile_role where user_profile_id = ? and role = 'orga'", profile);
        jdbc.update("update torg_user_profile set roles_verified = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC), profile);
        assertThat(call(post("/api/mission").contentType(MEDIA_TYPE).content(body), withOrga).getStatus())
                .isEqualTo(403);
    }

    @Test
    void aKeyAboveItsRateLimitAnswers429() throws Exception {
        String user = "keyrate" + run;
        UUID profile = profile(user, "handler");
        String key = key(profile, user);
        jdbc.update("update torg_api_key set rate_limit = 1 where owner_profile_id = ?", profile);

        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(200);
        MockHttpServletResponse limited = call(get("/api/user-profile/me"), key);
        assertThat(limited.getStatus()).isEqualTo(429);
        assertThat(Long.parseLong(limited.getHeader(HttpHeaders.RETRY_AFTER))).isBetween(1L, 60L);
    }

    @Test
    void theStoredDigestIsKeyedAndAPlainHashOfTheFirstVersionIsRefused() throws Exception {
        String user = "keydigest" + run;
        UUID profile = profile(user, "handler");
        String key = key(profile, user);
        String prefix = key.substring(0, PREFIX_LENGTH);
        String plainHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(key.getBytes(StandardCharsets.UTF_8)));

        // The configured test key of the field encryption computes the digest; the table names its id.
        assertThat(jdbc.queryForObject("select digest_key_id from torg_api_key where prefix = ?", String.class,
                prefix)).isEqualTo("test");
        assertThat(jdbc.queryForObject("select count(*) from torg_api_key where secret_hash = ?", Integer.class,
                plainHash)).isZero();
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(200);

        // Keys of the first version are not copied and stop working (ADR-064): a digest without key id is refused.
        jdbc.update("update torg_api_key set secret_hash = ?, digest_key_id = null where prefix = ?",
                plainHash, prefix);
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(401);
        jdbc.update("update torg_api_key set digest_key_id = 'retired' where prefix = ?", prefix);
        assertThat(call(get("/api/user-profile/me"), key).getStatus()).isEqualTo(401);
    }

    @Test
    void theWebUiDoesNotAcceptKeys() throws Exception {
        String user = "keyweb" + run;
        String key = key(profile(user, "handler"), user);

        // The page needs a login; the key of the REST API is no login of the UI.
        MockHttpServletResponse page = mvc.perform(get("/operative/new").header(HEADER, key)).andReturn()
                .getResponse();
        assertThat(page.getStatus()).isEqualTo(303);
    }
}
