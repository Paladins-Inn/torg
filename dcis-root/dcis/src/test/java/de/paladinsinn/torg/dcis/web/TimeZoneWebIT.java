/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The time zone of the DCIS web UI in the running application (ADR-044, ADR-056): the public time zone script, the
 * first login in the zone of the browser, the change of the zone on the profile form, and the pages in the zone of the
 * profile. The profiles are synthetic and named per run, so the shared database needs no cleanup.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class TimeZoneWebIT {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private UserProfileQuery query;
    @Autowired
    private UserProfileLoginAuthoritiesMapper syncMapper;

    private MockMvc mvc;
    private String run;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static OperativeCaller caller(final String userName) {
        return new OperativeCaller(userName, Set.of("HANDLER"), ISSUER, "sub-" + userName, null);
    }

    private UserProfile profile(final String userName) {
        login.signIn(new LoginIdentity(ISSUER, "sub-" + userName, userName, "SYN " + userName, null,
                Set.of("handler"), null));
        return query.findOwn(caller(userName)).orElseThrow();
    }

    private RequestPostProcessor as(final UserProfile profile) {
        List<GrantedAuthority> authorities = new ArrayList<>(List.of(new SimpleGrantedAuthority("ROLE_HANDLER"),
                new UserProfileAuthority(profile.getId())));
        return oidcLogin().idToken(token -> token.subject(profile.getSubject()).claim("iss", ISSUER)
                .claim("preferred_username", profile.getUserName())).authorities(authorities);
    }

    @Test
    void theTimeZoneScriptIsPublic() throws Exception {
        mvc.perform(get("/torg/js/time-zone.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TORG_TZ")));
        mvc.perform(get("/").cookie(new Cookie("TORG_TZ", "Asia%2FTokyo")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/torg/js/time-zone.js")));
    }

    @Test
    void theFirstLoginCreatesTheProfileInTheZoneOfTheBrowser() {
        String userName = "syn-zone-" + run;
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("TORG_TZ", "America%2FNew_York"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        syncMapper.mapAuthorities(List.of(new OidcUserAuthority(new OidcIdToken("token", Instant.now(),
                Instant.now().plusSeconds(60), Map.of("iss", ISSUER, "sub", "sub-" + userName,
                "preferred_username", userName)))));

        assertThat(query.findOwn(caller(userName)).orElseThrow().getTimeZone()).isEqualTo("America/New_York");
    }

    @Test
    void theOwnerChangesTheZoneAndThePagesFollowIt() throws Exception {
        UserProfile profile = profile("syn-tz-" + run);
        assertThat(profile.getTimeZone()).isEqualTo("UTC");

        mvc.perform(post("/user-profile/" + profile.getId() + "/edit").with(as(profile)).with(csrf())
                        .param("version", String.valueOf(profile.getVersion())).param("name", profile.getName())
                        .param("timeZone", "Asia/Tokyo"))
                .andExpect(status().isSeeOther());

        assertThat(query.findOwn(caller(profile.getUserName())).orElseThrow().getTimeZone()).isEqualTo("Asia/Tokyo");
        mvc.perform(get("/user-profile/" + profile.getId() + "/edit").with(as(profile)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<option value=\"Asia/Tokyo\" selected")));
        // The created timestamp of the profile shows in the zone of the profile.
        mvc.perform(get("/user-profile/" + profile.getId()).with(as(profile)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(" JST")));
    }

    @Test
    void anUnknownZoneIsRefusedAtTheForm() throws Exception {
        UserProfile profile = profile("syn-tz-bad-" + run);

        mvc.perform(post("/user-profile/" + profile.getId() + "/edit").with(as(profile)).with(csrf())
                        .param("version", String.valueOf(profile.getVersion())).param("name", profile.getName())
                        .param("timeZone", "Mars/Base"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("is no known time zone.")));
        assertThat(query.findOwn(caller(profile.getUserName())).orElseThrow().getTimeZone()).isEqualTo("UTC");
    }
}
