/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts the DCIS with an OIDC client registration: anonymous users are sent to the Keycloak login, logged-in
 * users pass the security chain.
 */
@SpringBootTest(properties = "kp.sso.groups-claim=dcis-groups")
@Import({TestcontainersConfiguration.class, DcisSsoSecurityIT.SsoRegistration.class})
class DcisSsoSecurityIT {
    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserProfileLoginAuthoritiesMapper mapper;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void anonymousUsersAreRedirectedToTheLoginForEverythingThatChangesData() throws Exception {
        // the home page names the reason and offers the login; the requested page is saved for the return
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/operative/new").session(session)).andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/?notice=login-required"));
        assertThat(session.getAttribute("SPRING_SECURITY_SAVED_REQUEST")).isNotNull();
        mvc.perform(get("/").queryParam("notice", "login-required").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/oauth2/authorization/sso\"")));
        // the login itself still starts at the identity provider
        mvc.perform(get("/oauth2/authorization/sso").session(session)).andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", startsWith("https://sso.example.invalid/auth")));
    }

    @Test
    void fragmentsAndResourcesAreNotSavedForTheReturnAfterTheLogin() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/operative/new").header("HX-Request", "true").session(session))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("HX-Redirect", "/?notice=login-required"));
        mvc.perform(get("/css/missing.css").session(session)).andExpect(status().isUnauthorized());
        assertThat(session.getAttribute("SPRING_SECURITY_SAVED_REQUEST")).isNull();
    }

    @Test
    void aFailedLoginLeadsToTheHomePageWithANotificationThatOffersTheLoginAgain() throws Exception {
        // before, Spring sent the failed callback to /login?error, which answered a bare 401
        mvc.perform(get("/login/oauth2/code/sso").queryParam("error", "access_denied").queryParam("state", "x"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/?notice=login-failed"));
        // a callback without a started login (expired or forged state) ends alike
        mvc.perform(get("/login/oauth2/code/sso").queryParam("code", "c").queryParam("state", "x"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/?notice=login-failed"));
        mvc.perform(get("/").queryParam("notice", "login-failed"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-torg-toast-code=\"login-failed\"")))
                .andExpect(result -> {
                    String html = result.getResponse().getContentAsString();
                    int start = html.indexOf("id=\"dcis-toast-container\"");
                    org.assertj.core.api.Assertions.assertThat(start).isGreaterThanOrEqualTo(0);
                    org.assertj.core.api.Assertions.assertThat(html.substring(start, html.indexOf("<main", start)))
                            .contains("class=\"toast show torg-toast torg-toast-warning")
                            .contains("data-torg-toast-code=\"login-failed\"")
                            .contains("href=\"/oauth2/authorization/sso\"")
                            .doesNotContain("role=");
                })
                .andExpect(content().string(containsString("href=\"/oauth2/authorization/sso\"")));
    }

    @Test
    void theListIsPublic() throws Exception {
        mvc.perform(get("/operative")).andExpect(status().isOk());
    }

    @Test
    void loggedInUsersPassTheSecurityChain() throws Exception {
        mvc.perform(get("/operative/new").with(oidcLogin())).andExpect(status().isOk());
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void groupClaimIsConfigurable() {
        OAuth2UserAuthority authority = new OAuth2UserAuthority(Map.of("sub", "orga", "dcis-groups", List.of("/orga")));

        assertThat(mapper.mapAuthorities(List.of(authority)))
                .extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_ORGA");

        // A role group without path grants no role (ADR-056): Keycloak sends bare names for nested groups, too.
        OAuth2UserAuthority bare = new OAuth2UserAuthority(Map.of("sub", "orga", "dcis-groups", List.of("orga")));
        assertThat(mapper.mapAuthorities(List.of(bare)))
                .extracting(GrantedAuthority::getAuthority)
                .doesNotContain("ROLE_ORGA");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class SsoRegistration {
        @Bean
        ClientRegistrationRepository clientRegistrationRepository() {
            return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("sso")
                    .clientId("dcis")
                    .clientSecret("secret")
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                    .scope("openid")
                    .authorizationUri("https://sso.example.invalid/auth")
                    .tokenUri("https://sso.example.invalid/token")
                    .jwkSetUri("https://sso.example.invalid/certs")
                    .userInfoUri("https://sso.example.invalid/userinfo")
                    .userNameAttributeName("preferred_username")
                    .build());
        }
    }
}
