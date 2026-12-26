/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CodexLogoutSuccessTest {
    private static final String END_SESSION = "https://sso.example.org/realms/test/protocol/openid-connect/logout";

    private static InMemoryClientRegistrationRepository registrations() {
        return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("sso")
                .clientId("client").clientSecret("secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/sso")
                .authorizationUri("https://sso.example.org/auth").tokenUri("https://sso.example.org/token")
                .providerConfigurationMetadata(Map.of("end_session_endpoint", END_SESSION))
                .build());
    }

    private static OAuth2AuthenticationToken oidcSignIn() {
        OidcIdToken token = new OidcIdToken("id-token-value", Instant.EPOCH, Instant.EPOCH.plusSeconds(60),
                Map.of("sub", "subject"));
        return new OAuth2AuthenticationToken(new DefaultOidcUser(List.of(), token), List.of(), "sso");
    }

    private static String logout(final org.springframework.security.web.authentication.logout.LogoutSuccessHandler
                                         handler, final Authentication authentication) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/logout");
        request.setScheme("https");
        request.setServerName("app.example.org");
        request.setServerPort(443);
        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onLogoutSuccess(request, response, authentication);
        return response.getRedirectedUrl();
    }

    @Test
    void anOidcSignInEndsTheSessionAtTheIdentityProvider() throws Exception {
        String target = logout(CodexLogoutSuccess.handler(registrations()), oidcSignIn());

        assertThat(target).startsWith(END_SESSION + "?")
                .contains("id_token_hint=id-token-value")
                .contains("post_logout_redirect_uri=https://app.example.org/login?logout");
    }

    @Test
    void anOidcSignInWithTheLibraryOfTheProfileKeyEndsTheSessionAtTheIdentityProviderToo() throws Exception {
        var combined = de.paladinsinn.torg.codex.api.security.CodexReaderOidcAuthentication.of(oidcSignIn(),
                new de.paladinsinn.security.DriveThruUserDetails(new de.paladinsinn.drivethru.token.DrivethruToken(),
                        List.of("core-rulebook")));

        String target = logout(CodexLogoutSuccess.handler(registrations()), combined);

        assertThat(target).startsWith(END_SESSION + "?").contains("id_token_hint=id-token-value");
    }

    @Test
    void anotherSignInGoesToTheTargetDirectly() throws Exception {
        String target = logout(CodexLogoutSuccess.handler(registrations()), new TestingAuthenticationToken("reader", "key"));

        assertThat(target).isEqualTo(CodexLogoutSuccess.TARGET);
    }

    @Test
    void withoutSsoTheLogoutGoesToTheTargetDirectly() throws Exception {
        assertThat(logout(CodexLogoutSuccess.handler(null), oidcSignIn())).isEqualTo(CodexLogoutSuccess.TARGET);
    }
}
