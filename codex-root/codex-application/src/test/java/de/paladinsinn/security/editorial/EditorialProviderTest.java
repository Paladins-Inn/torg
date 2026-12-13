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
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.AUDIENCE;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.BROWSER_CLIENT;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.ISSUER;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.longAgo;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.accessToken;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.browser;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.jwtProperties;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.protection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies that the editorial provider only activates for a complete, consistent identity-provider configuration
 * and accepts only unexpired editorial access credentials of the configured issuer and audience (ADR-007, ADR-025).
 */
class EditorialProviderTest {

    private final JwtDecoder decoder = mock(JwtDecoder.class);

    @Test
    void withoutClientRegistrationsTheProviderStaysDisabled() {
        var provider = EditorialProvider.configuredProvider(objects(null), objects(decoder), resources());

        assertThat(provider.configured()).isFalse();
        assertThat(provider.protection).isNull();
        assertThat(provider.findByRegistrationId("editorial")).isNull();
    }

    @Test
    void registeredEditorialClientsActivateTheProvider() {
        ClientRegistrationRepository clients = new InMemoryClientRegistrationRepository(browser(), protection());

        var provider = EditorialProvider.configuredProvider(objects(clients), objects(decoder), resources());

        assertThat(provider.configured()).isTrue();
        assertThat(provider.audience()).isEqualTo(AUDIENCE);
        assertThat(provider.issuer()).isEqualTo(ISSUER);
        assertThat(provider.findByRegistrationId("editorial").getClientId()).isEqualTo(BROWSER_CLIENT);
        assertThat(provider.findByRegistrationId("editorial-protection")).isNull();
    }

    static Stream<Arguments> incompleteConfigurations() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        var jwt = jwtProperties();
        return Stream.of(
                Arguments.of("no browser client", new EditorialProvider(null, protection(), jwt, decoder)),
                Arguments.of("no protection client", new EditorialProvider(browser(), null, jwt, decoder)),
                Arguments.of("no decoder", new EditorialProvider(browser(), protection(), jwt, null)),
                Arguments.of("no issuer", new EditorialProvider(browser(), protection(),
                        jwtProperties(null, List.of(AUDIENCE)), decoder)),
                Arguments.of("browser of another issuer", new EditorialProvider(
                        browser(b -> b.issuerUri("https://other.example.test")), protection(), jwt, decoder)),
                Arguments.of("protection of another issuer", new EditorialProvider(browser(),
                        protection(b -> b.issuerUri("https://other.example.test")), jwt, decoder)),
                Arguments.of("browser without openid", new EditorialProvider(browser(b -> b.scope("profile")),
                        protection(), jwt, decoder)),
                Arguments.of("browser acting as audience", new EditorialProvider(browser(b -> b.clientId(AUDIENCE)),
                        protection(), jwt, decoder)),
                Arguments.of("foreign redirect", new EditorialProvider(
                        browser(b -> b.redirectUri("{baseUrl}/login/oauth2/code/editorial")), protection(), jwt,
                        decoder)),
                Arguments.of("browser without code flow", new EditorialProvider(
                        browser(b -> b.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)), protection(),
                        jwt, decoder)),
                Arguments.of("protection without client credentials", new EditorialProvider(browser(),
                        protection(b -> b.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                                .redirectUri("{baseUrl}/x").authorizationUri(ISSUER + "/auth")), jwt, decoder)),
                Arguments.of("browser without secret", new EditorialProvider(browser(b -> b.clientSecret(" ")),
                        protection(), jwt, decoder)),
                Arguments.of("protection without secret", new EditorialProvider(browser(),
                        protection(b -> b.clientSecret("")), jwt, decoder)),
                Arguments.of("audience not accepted", new EditorialProvider(browser(), protection(),
                        jwtProperties(ISSUER, List.of("someone-else")), decoder)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("incompleteConfigurations")
    void incompleteOrInconsistentConfigurationsStayDisabled(String reason, EditorialProvider provider) {
        assertThat(provider.configured()).as(reason).isFalse();
    }

    @Test
    void validCredentialsAreReturnedUnchanged() {
        Jwt jwt = accessToken();
        when(decoder.decode("token")).thenReturn(jwt);

        assertThat(EditorialSecurityFixtures.provider(decoder).decode("token")).isSameAs(jwt);
    }

    static Stream<Arguments> rejectedCredentials() {
        Consumer<Jwt.Builder> noExpiry = b -> b.claims(c -> {
            c.remove(JwtClaimNames.EXP);
            c.remove(JwtClaimNames.IAT);
        });
        return Stream.of(
                Arguments.of("without expiry", noExpiry),
                Arguments.of("expired", (Consumer<Jwt.Builder>) b -> b.issuedAt(longAgo())
                        .expiresAt(Instant.now().minusSeconds(1))),
                Arguments.of("without audience", (Consumer<Jwt.Builder>) b -> b.claims(c -> c.remove(JwtClaimNames.AUD))),
                Arguments.of("for another audience", (Consumer<Jwt.Builder>) b -> b.audience(List.of(BROWSER_CLIENT))),
                Arguments.of("of another issuer", (Consumer<Jwt.Builder>) b -> b.issuer("https://other.example.test")),
                Arguments.of("without subject", (Consumer<Jwt.Builder>) b -> b.subject(" ")),
                Arguments.of("of another token use", (Consumer<Jwt.Builder>) b -> b.claim("typ", "ID")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejectedCredentials")
    void invalidCredentialsAreRejected(String reason, Consumer<Jwt.Builder> breakage) {
        when(decoder.decode("token")).thenReturn(accessToken(breakage));

        assertThatThrownBy(() -> EditorialSecurityFixtures.provider(decoder).decode("token")).as(reason)
                .isInstanceOf(BadJwtException.class).hasMessage("Invalid editorial access credential");
    }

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
