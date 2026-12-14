/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

/** An OIDC client registration named {@code sso} so the UI chain enables the login. */
@TestConfiguration(proxyBeanMethods = false)
public class TestSsoRegistration {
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
