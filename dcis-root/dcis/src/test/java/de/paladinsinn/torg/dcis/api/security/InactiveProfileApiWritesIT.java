/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.api.BearerTokenApiTestSupport;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Base64;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * A locked or closed user profile writes no DCIS data (ADR-056, ADR-064): its bearer token keeps the profile for the
 * endpoints of torg-security that a closed owner needs (the own profile, the restore), but the DCIS gives it no
 * ownership, so it neither registers nor changes an operative, and the rule of all other requests refuses its writes
 * that need no profile, such as the upload of an image. All users are synthetic.
 */
class InactiveProfileApiWritesIT extends BearerTokenApiTestSupport {
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String OPERATIVES = "/api/operative";
    private static final String PROFILES = "/api/user-profile";
    private static final String IMAGES = "/api/images";
    private static final String REALM = "inactive";
    private static final String FACTION = "delphi-council";
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGP4z8DwHwAFAAH/iZk9HQAAAABJRU5ErkJggg==");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private OperativeCommand operatives;
    @Autowired
    private OperativeQuery operativeQuery;
    @Autowired
    private UserProfileCommand profiles;
    @Autowired
    private AccountLifecycle lifecycle;

    private MockMvc mvc;
    private String run;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    private static MockHttpServletRequestBuilder as(final MockHttpServletRequestBuilder request, final String user) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_handler_" + REALM);
    }

    private static String body(final String name) {
        return "{\"name\":\"" + name + "\",\"cosm\":\"core-earth\",\"occupation\":\"Realm Runner\","
                + "\"description\":\"Experienced field operator\"}";
    }

    private MockHttpServletResponse call(final MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    /** Signs the user in once, so the profile exists; bearer tokens of the user come only after the change. */
    private UUID profileOf(final String user, final String role) {
        return login.signIn(new LoginIdentity(ISSUER_PREFIX + REALM, "sub-" + user, user, user, null, Set.of(role),
                null)).profileId();
    }

    /**
     * Registers an operative of the user while the profile is active, through the use case: a bearer token
     * remembers the state of its profile for a short time (BearerTokenProfileResolver), so the first token request
     * of the user comes after the lock or the closing.
     */
    private String operativeOf(final String user, final UUID profile) {
        OperativeCaller owner = new OperativeCaller(user, Set.of("HANDLER"), ISSUER_PREFIX + REALM, "sub-" + user,
                profile);
        return operatives.save(FACTION, operativeQuery.newOperative(FACTION, profile).toBuilder()
                .name("Op-" + UUID.randomUUID().toString().substring(0, 8)).occupation("Realm Runner")
                .cosm("core-earth").description("Experienced field operator").build(), owner).getId().toString();
    }

    private void assertNoWrites(final String user, final String operative) throws Exception {
        assertThat(call(as(put(PROFILES + "/" + profileOf(user, "handler") + "/blacklist"), user)
                .contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content("{\"blacklist\":[]}")).getStatus())
                .as("an inactive profile changes not even its own blacklist").isEqualTo(403);
        assertThat(call(as(post(OPERATIVES), user).contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content(body("Op-" + UUID.randomUUID().toString().substring(0, 8)))).getStatus())
                .as("an inactive profile registers no operative").isEqualTo(403);
        assertThat(call(as(put(OPERATIVES + "/" + operative), user).contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content(body("Op-Renamed-" + run))).getStatus())
                .as("an inactive profile changes not even its own operative").isEqualTo(403);
        assertThat(mvc.perform(multipart(IMAGES).file(new MockMultipartFile("file", "a.png", "image/png", PNG))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_handler_" + REALM)).andReturn().getResponse()
                .getStatus()).as("an inactive profile uploads no image (a write without profile)").isEqualTo(403);
    }

    @Test
    void aLockedProfileWritesNoOperative() throws Exception {
        String user = "locked" + run;
        UUID profile = profileOf(user, "handler");
        String operative = operativeOf(user, profile);
        String admin = "admin" + run;
        profiles.lock(profile, new SecurityCaller(profileOf(admin, "admin"), ISSUER_PREFIX + REALM, "sub-" + admin,
                Set.of("admin")));

        assertNoWrites(user, operative);
    }

    @Test
    void aClosedProfileWritesNoOperativeButReadsAndRestoresTheOwnProfile() throws Exception {
        String user = "closed" + run;
        UUID profile = profileOf(user, "handler");
        String operative = operativeOf(user, profile);
        lifecycle.close(profile);

        assertNoWrites(user, operative);
        assertThat(call(as(get(PROFILES + "/me"), user).accept(MEDIA_TYPE)).getStatus())
                .as("the closed owner reads the own profile").isEqualTo(200);
        assertThat(call(as(post(PROFILES + "/" + profile + "/restore"), user).accept(MEDIA_TYPE)).getStatus())
                .as("the closed owner restores the own profile").isEqualTo(200);
    }
}
