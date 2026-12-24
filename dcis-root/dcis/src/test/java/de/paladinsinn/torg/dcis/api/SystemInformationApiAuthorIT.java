/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.dcis.api.security.ApiKeyAuthenticationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The author of a system information written through the REST API is the name of the user profile that the claims
 * {@code iss} and {@code sub} identify, for a bearer token and for an API key, and the name of the login for a user
 * without a profile (ADR-059, ADR-056, ADR-061). All users are synthetic and removed afterwards.
 */
class SystemInformationApiAuthorIT extends BearerTokenApiTestSupport {
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/system-information";
    private static final String BODY = "{\"texts\":{\"en\":\"Maintenance\"},\"start\":\"2026-12-24T00:00:00Z\"}";
    private static final String REALM = "sysinfo-author";
    private static final String ISSUER = ISSUER_PREFIX + REALM;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SystemInformationCommand command;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private ApiKeyCommand keys;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private final List<UUID> profiles = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        command.withdraw(new SystemInformationCaller("cleanup", true));
    }

    @AfterEach
    void tearDown() {
        command.withdraw(new SystemInformationCaller("cleanup", true));
        for (UUID id : profiles) {
            jdbc.update("delete from dcis_api_key where owner_profile_id = ?", id);
            jdbc.update("delete from dcis_user_profile_role where user_profile_id = ?", id);
            jdbc.update("delete from history_entry where owner_id = ? or creator_profile_id = ?", id, id);
            jdbc.update("delete from dcis_user_profile where id = ?", id);
        }
    }

    /** Signs a synthetic admin in to the web UI, which creates the profile, and marks its roles as checked now. */
    private UUID profile(final String user, final String name) {
        UUID id = login.signIn(new LoginIdentity(ISSUER, "sub-" + user, user, name, null, Set.of("ADMIN")))
                .profileId();
        profiles.add(id);
        jdbc.update("update dcis_user_profile set roles_verified = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC), id);
        return id;
    }

    @Test
    void aBearerTokenStoresTheNameOfTheProfileOfIssuerAndSubject() throws Exception {
        profile("sysauthor", "SYN Author Name");

        mvc.perform(post(BASE).header(HttpHeaders.AUTHORIZATION, "Bearer sysauthor_admin_" + REALM)
                        .contentType(MEDIA_TYPE).content(BODY))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.author").value("SYN Author Name"));
    }

    @Test
    void anApiKeyStoresTheNameOfItsProfile() throws Exception {
        UUID profile = profile("syskeyauthor", "SYN Key Author");
        String key = keys.create(profile, new ApiKeyDetails("SYN key", Set.of(UserRole.ADMIN),
                OffsetDateTime.now(ZoneOffset.UTC).plusDays(1)), new OperativeCaller("syskeyauthor", Set.of(),
                profile)).secret();

        mvc.perform(post(BASE).header(ApiKeyAuthenticationFilter.HEADER, key).contentType(MEDIA_TYPE)
                        .content(BODY))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.author").value("SYN Key Author"));
    }

    @Test
    void aUserWithoutAProfileStoresTheNameOfTheLogin() throws Exception {
        mvc.perform(post(BASE).header(HttpHeaders.AUTHORIZATION, "Bearer sysnoprofile_admin_" + REALM)
                        .contentType(MEDIA_TYPE).content(BODY))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.author").value("sysnoprofile"));
    }
}
