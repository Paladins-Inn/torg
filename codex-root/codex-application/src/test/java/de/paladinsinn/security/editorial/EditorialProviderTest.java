/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;
import java.util.stream.Stream;

import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.AUDIENCE;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.BROWSER_CLIENT;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.ISSUER;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.accessToken;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.browser;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.jwtProperties;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies that the editorial provider only activates for a complete, consistent configuration of the registration
 * {@code sso} and hands the bearer tokens to Spring Boot's decoder (ADR-007, ADR-025).
 */
class EditorialProviderTest {

    private final JwtDecoder decoder = mock(JwtDecoder.class);

    @Test
    void withoutClientRegistrationsTheProviderStaysDisabled() {
        var provider = EditorialProvider.configuredProvider(objects(null), objects(decoder), resources());

        assertThat(provider.configured()).isFalse();
        assertThat(provider.findByRegistrationId(EditorialProvider.REGISTRATION)).isNull();
    }

    @Test
    void theRegistrationSsoActivatesTheProvider() {
        ClientRegistrationRepository clients = new InMemoryClientRegistrationRepository(browser());

        var provider = EditorialProvider.configuredProvider(objects(clients), objects(decoder), resources());

        assertThat(provider.configured()).isTrue();
        assertThat(provider.issuer()).isEqualTo(ISSUER);
        assertThat(provider.findByRegistrationId("sso").getClientId()).isEqualTo(BROWSER_CLIENT);
        assertThat(provider.findByRegistrationId("editorial")).isNull();
        assertThat(EditorialProvider.REDIRECT_URI).isEqualTo("{baseUrl}/admin/login/oauth2/code/sso");
    }

    @Test
    void aRegistrationWithAnotherIdLeavesTheProviderDisabled() {
        ClientRegistrationRepository clients = new InMemoryClientRegistrationRepository(
                browser(b -> b.registrationId("editorial")));

        var provider = EditorialProvider.configuredProvider(objects(clients), objects(decoder), resources());

        assertThat(provider.configured()).isFalse();
    }

    static Stream<Arguments> incompleteConfigurations() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        var jwt = jwtProperties();
        return Stream.of(
                Arguments.of("no browser client", new EditorialProvider(null, jwt, decoder)),
                Arguments.of("no decoder", new EditorialProvider(browser(), jwt, null)),
                Arguments.of("no issuer", new EditorialProvider(browser(),
                        jwtProperties(null, List.of(AUDIENCE)), decoder)),
                Arguments.of("blank issuer", new EditorialProvider(browser(),
                        jwtProperties(" ", List.of(AUDIENCE)), decoder)),
                Arguments.of("browser of another issuer", new EditorialProvider(
                        browser(b -> b.issuerUri("https://other.example.test")), jwt, decoder)),
                Arguments.of("browser without openid", new EditorialProvider(browser(b -> b.scope("profile")),
                        jwt, decoder)),
                Arguments.of("foreign redirect", new EditorialProvider(
                        browser(b -> b.redirectUri("{baseUrl}/login/oauth2/code/sso")), jwt, decoder)),
                Arguments.of("browser without code flow", new EditorialProvider(
                        browser(b -> b.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)),
                        jwt, decoder)),
                Arguments.of("browser without secret", new EditorialProvider(browser(b -> b.clientSecret(" ")),
                        jwt, decoder)),
                Arguments.of("no audience", new EditorialProvider(browser(),
                        jwtProperties(ISSUER, List.of()), decoder)),
                Arguments.of("only blank audiences", new EditorialProvider(browser(),
                        jwtProperties(ISSUER, List.of("", " ")), decoder)));
    }

    @Test
    void theApiAudienceIsIndependentOfTheClientId() {
        var provider = new EditorialProvider(browser(), jwtProperties(ISSUER, List.of(" ", "another-api")),
                mock(JwtDecoder.class));

        assertThat(provider.configured()).isTrue();
        assertThat(provider.findByRegistrationId("sso").getClientId()).isEqualTo(BROWSER_CLIENT);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("incompleteConfigurations")
    void incompleteOrInconsistentConfigurationsStayDisabled(String reason, EditorialProvider provider) {
        assertThat(provider.configured()).as(reason).isFalse();
    }

    @Test
    void credentialsOfTheDecoderAreReturnedUnchanged() {
        Jwt jwt = accessToken();
        when(decoder.decode("token")).thenReturn(jwt);

        assertThat(EditorialSecurityFixtures.provider(decoder).decode("token")).isSameAs(jwt);
    }

    /** Spring Boot's decoder validates issuer, audience, and lifetime; its rejections reach the caller unchanged. */
    @Test
    void decoderFailuresPropagate() {
        when(decoder.decode("token")).thenThrow(new BadJwtException("signature"));

        assertThatThrownBy(() -> EditorialSecurityFixtures.provider(decoder).decode("token"))
                .isInstanceOf(BadJwtException.class).hasMessage("signature");
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> objects(T value) {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(value);
        return provider;
    }

    private static OAuth2ResourceServerProperties resources() {
        var properties = new OAuth2ResourceServerProperties();
        properties.getJwt().setIssuerUri(ISSUER);
        properties.getJwt().setAudiences(List.of(AUDIENCE));
        return properties;
    }
}
