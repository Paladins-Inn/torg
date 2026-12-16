/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationRegistry;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationResources;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Registers committed publications with the Keycloak Protection API (ADR-007, ADR-025) and stores the resource
 * mapping that scoped editorial permissions are resolved against.
 *
 * <p>Registration is retry-safe and idempotent: an existing mapping is reused without a call, and a resource
 * that already exists at Keycloak (for example after a lost response) is looked up by its exact name. A failed
 * registration leaves the publication unmapped, so scoped editors stay denied until a later write or
 * {@link #reconcile()} succeeds. Registration only creates the resource with its read/write scopes; it never
 * assigns roles, editorial grants or reader ownership. Logs carry no tokens or subjects.
 */
@Slf4j
@RequiredArgsConstructor
public final class KeycloakEditorialPublicationRegistry implements EditorialPublicationRegistry {
    private static final String RESOURCE_TYPE = "urn:torg-codex:publication";
    private static final List<String> SCOPES = List.of("publication:read", "publication:write");
    private final EditorialProvider provider;
    private final EditorialPublicationResources resources;
    private final RestClient client;

    @Override
    public boolean register(UUID publicationId, String codexId) {
        if (resources.resourceOf(publicationId).isPresent()) {
            return true;
        }
        try {
            String resourceId = resource(protectionToken(), "publication:" + codexId);
            resources.register(publicationId, resourceId);
            log.atInfo().addKeyValue("publication", publicationId).addKeyValue("outcome", "registered")
                    .log("Editorial publication resource registered");
            return true;
        } catch (RestClientException | IllegalStateException | IllegalArgumentException failure) {
            log.atWarn().addKeyValue("publication", publicationId).addKeyValue("outcome", "failed")
                    .log("Editorial publication resource registration failed; scoped access stays denied");
            return false;
        }
    }

    @Override
    public int reconcile() {
        int added = 0;
        for (var publication : resources.unregistered().entrySet()) {
            if (register(publication.getKey(), publication.getValue())) {
                added++;
            }
        }
        return added;
    }

    private String resource(String token, String name) {
        String endpoint = provider.issuer() + "/authz/protection/resource_set";
        try {
            var created = client.post().uri(endpoint).contentType(MediaType.APPLICATION_JSON)
                    .headers(h -> h.setBearerAuth(token))
                    .body(Map.of("name", name, "type", RESOURCE_TYPE, "resource_scopes", SCOPES,
                            "ownerManagedAccess", false))
                    .retrieve().body(new ParameterizedTypeReference<Map<String, Object>>() {
                    });
            if (created != null && created.get("_id") instanceof String id) {
                return valid(id);
            }
            throw new IllegalStateException("Missing resource identifier");
        } catch (HttpClientErrorException conflict) {
            if (conflict.getStatusCode() != HttpStatus.CONFLICT) {
                throw conflict;
            }
            var existing = client.get().uri(endpoint + "?name={name}&exactName=true", name)
                    .headers(h -> h.setBearerAuth(token)).retrieve()
                    .body(new ParameterizedTypeReference<List<String>>() {
                    });
            if (existing == null || existing.size() != 1) {
                throw new IllegalStateException("Ambiguous existing resource");
            }
            return valid(existing.getFirst());
        }
    }

    private String protectionToken() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        var pat = client.post().uri(provider.protection.getProviderDetails().getTokenUri())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .headers(h -> h.setBasicAuth(provider.audience(), provider.protection.getClientSecret()))
                .body(form).retrieve().body(new ParameterizedTypeReference<Map<String, Object>>() {
                });
        if (pat == null || !(pat.get("access_token") instanceof String token) || token.isBlank()) {
            throw new IllegalStateException("No protection API token");
        }
        return token;
    }

    private static String valid(String resourceId) {
        if (resourceId.isBlank() || resourceId.contains("#")) {
            throw new IllegalStateException("Invalid resource identifier");
        }
        return resourceId;
    }
}
