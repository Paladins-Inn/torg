/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * With an OIDC client registration, an anonymous request of the editor area starts the login of the identity provider,
 * the public pages stay public, and the logout returns to the main page (ADR-064, ADR-065). The registration names its
 * endpoints, so no identity provider is called.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, CenOidcLoginIT.Registration.class})
class CenOidcLoginIT {
    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    /**
     * @return a synthetic client registration {@code sso} with fixed endpoints.
     */
    static ClientRegistration registration() {
        return ClientRegistration.withRegistrationId("sso").clientId("cen").clientSecret("syn-secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}").scope("openid")
                .authorizationUri("https://sso.example.invalid/auth").tokenUri("https://sso.example.invalid/token")
                .jwkSetUri("https://sso.example.invalid/certs").userInfoUri("https://sso.example.invalid/userinfo")
                .userNameAttributeName("preferred_username").build();
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void theEditorAreaStartsTheLoginAndThePublicPagesStayPublic() throws Exception {
        mvc.perform(get("/editor/drafts")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/oauth2/authorization/sso"));
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(post("/logout").with(csrf())).andExpect(redirectedUrl("/"));
    }

    @Test
    void theProfilePagesStartTheLogin() throws Exception {
        mvc.perform(get("/user-profile/me")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/oauth2/authorization/sso"));
    }

    /** The client registration of the test. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Registration {
        @Bean
        ClientRegistrationRepository clientRegistrationRepository() {
            return new InMemoryClientRegistrationRepository(registration());
        }
    }
}
