/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationResources;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.AUDIENCE;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.ISSUER;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.PROTECTION_SECRET;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.TOKEN_URI;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Verifies the retry-safe, idempotent publication registration of {@link KeycloakEditorialPublicationRegistry}
 * against a simulated Keycloak Protection API (ADR-025): failures leave publications unmapped and are never thrown.
 */
class KeycloakEditorialPublicationRegistryTest {

    private static final String RESOURCE_SET = ISSUER + "/authz/protection/resource_set";
    private static final String PAT = "{\"access_token\":\"pat\"}";

    private final EditorialPublicationResources resources = mock(EditorialPublicationResources.class);
    private final UUID publication = UUID.randomUUID();
    private MockRestServiceServer server;
    private KeycloakEditorialPublicationRegistry registry;

    @BeforeEach
    void setUp() {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        registry = new KeycloakEditorialPublicationRegistry(EditorialSecurityFixtures.provider(mock(JwtDecoder.class)),
                resources, builder.build());
        when(resources.resourceOf(any())).thenReturn(Optional.empty());
    }

    @Test
    void existingMappingsAreReusedWithoutCallingKeycloak() {
        when(resources.resourceOf(publication)).thenReturn(Optional.of("res-core"));

        assertThat(registry.register(publication, "core-rulebook")).isTrue();
        verify(resources, never()).register(any(), anyString());
        server.verify();
    }

    @Test
    void newPublicationsAreRegisteredWithReadAndWriteScopes() {
        var basic = Base64.getEncoder().encodeToString((AUDIENCE + ":" + PROTECTION_SECRET)
                .getBytes(StandardCharsets.UTF_8));
        server.expect(requestTo(TOKEN_URI)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Basic " + basic))
                .andRespond(withSuccess(PAT, MediaType.APPLICATION_JSON));
        server.expect(requestTo(RESOURCE_SET)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer pat"))
                .andExpect(jsonPath("$.name").value("publication:core-rulebook"))
                .andExpect(jsonPath("$.type").value("urn:torg-codex:publication"))
                .andExpect(jsonPath("$.resource_scopes[0]").value("publication:read"))
                .andExpect(jsonPath("$.resource_scopes[1]").value("publication:write"))
                .andExpect(jsonPath("$.ownerManagedAccess").value(false))
                .andRespond(withSuccess("{\"_id\":\"res-core\"}", MediaType.APPLICATION_JSON));

        assertThat(registry.register(publication, "core-rulebook")).isTrue();
        verify(resources).register(publication, "res-core");
        server.verify();
    }

    @Test
    void alreadyExistingResourcesAreLookedUpByTheirExactName() {
        server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess(PAT, MediaType.APPLICATION_JSON));
        server.expect(requestTo(RESOURCE_SET)).andRespond(withStatus(HttpStatus.CONFLICT));
        server.expect(requestTo(RESOURCE_SET + "?name=publication%3Acore-rulebook&exactName=true"))
                .andExpect(method(HttpMethod.GET)).andExpect(header("Authorization", "Bearer pat"))
                .andRespond(withSuccess("[\"res-existing\"]", MediaType.APPLICATION_JSON));

        assertThat(registry.register(publication, "core-rulebook")).isTrue();
        verify(resources).register(publication, "res-existing");
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "[]", "[\"a\",\"b\"]", "[\"res#1\"]"})
    void ambiguousOrInvalidExistingResourcesLeaveThePublicationUnmapped(String lookup) {
        server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess(PAT, MediaType.APPLICATION_JSON));
        server.expect(requestTo(RESOURCE_SET)).andRespond(withStatus(HttpStatus.CONFLICT));
        server.expect(requestTo(RESOURCE_SET + "?name=publication%3Acore-rulebook&exactName=true"))
                .andRespond(withSuccess(lookup, MediaType.APPLICATION_JSON));

        assertThat(registry.register(publication, "core-rulebook")).isFalse();
        verify(resources, never()).register(any(), anyString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{\"_id\":5}", "{\"_id\":\" \"}", "{\"_id\":\"res#core\"}"})
    void unusableCreatedResourcesLeaveThePublicationUnmapped(String created) {
        server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess(PAT, MediaType.APPLICATION_JSON));
        server.expect(requestTo(RESOURCE_SET)).andRespond(withSuccess(created, MediaType.APPLICATION_JSON));

        assertThat(registry.register(publication, "core-rulebook")).isFalse();
        verify(resources, never()).register(any(), anyString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{\"access_token\":1}", "{\"access_token\":\"\"}"})
    void unusableProtectionTokensLeaveThePublicationUnmapped(String token) {
        server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess(token, MediaType.APPLICATION_JSON));

        assertThat(registry.register(publication, "core-rulebook")).isFalse();
        server.verify();
    }

    @Test
    void rejectedRegistrationsLeaveThePublicationUnmapped() {
        server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess(PAT, MediaType.APPLICATION_JSON));
        server.expect(requestTo(RESOURCE_SET)).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThat(registry.register(publication, "core-rulebook")).isFalse();
        verify(resources, never()).register(any(), anyString());
    }

    @Test
    void unreachableProtectionApiLeavesThePublicationUnmapped() {
        server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(registry.register(publication, "core-rulebook")).isFalse();
    }

    @Test
    void rejectedMappingsAreReportedAsFailures() {
        server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess(PAT, MediaType.APPLICATION_JSON));
        server.expect(requestTo(RESOURCE_SET)).andRespond(withSuccess("{\"_id\":\"res-core\"}",
                MediaType.APPLICATION_JSON));
        doThrow(new IllegalArgumentException("duplicate")).when(resources).register(publication, "res-core");

        assertThat(registry.register(publication, "core-rulebook")).isFalse();
    }

    @Test
    void reconcileCountsOnlyNewlyMappedPublications() {
        UUID mapped = UUID.randomUUID();
        UUID failing = UUID.randomUUID();
        var unregistered = new LinkedHashMap<UUID, String>();
        unregistered.put(mapped, "core-rulebook");
        unregistered.put(failing, "sourcebook-orrorsh");
        when(resources.unregistered()).thenReturn(unregistered);
        server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess(PAT, MediaType.APPLICATION_JSON));
        server.expect(requestTo(RESOURCE_SET)).andRespond(withSuccess("{\"_id\":\"res-core\"}",
                MediaType.APPLICATION_JSON));
        server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(registry.reconcile()).isEqualTo(1);
        verify(resources).register(eq(mapped), eq("res-core"));
        verify(resources, never()).register(eq(failing), anyString());
        server.verify();
    }
}
