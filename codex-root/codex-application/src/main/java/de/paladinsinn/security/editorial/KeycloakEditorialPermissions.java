/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialActorPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort.UnavailableException;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationResources;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RequiredArgsConstructor
public class KeycloakEditorialPermissions implements EditorialPermissionsPort, EditorialActorPort {
    private static final String CHIEF = "ROLE_CHIEF_EDITOR";
    private static final String EDITOR = "ROLE_EDITOR_";
    private final EditorialProvider provider;
    private final EditorialIdentityPort identities;
    private final EditorialPublicationResources publications;
    private final RestClient client;

    Collection<GrantedAuthority> roles(Map<String, Object> claims) {
        if (!(claims.get("resource_access") instanceof Map<?, ?> clients)
                || !(clients.get(provider.audience()) instanceof Map<?, ?> app)
                || !(app.get("roles") instanceof List<?> roles)) {
            return List.of();
        }
        return roles.stream().filter(String.class::isInstance).map(String.class::cast)
                .filter(s -> CHIEF.equals(s) || s.startsWith(EDITOR) && s.length() > EDITOR.length())
                .distinct().map(s -> (GrantedAuthority) new SimpleGrantedAuthority(s)).toList();
    }

    record Eligible(boolean chief, Map<String, String> resources) {
    }

    /**
     * Verified identity claims of unexpired editorial credentials.
     * @param subject verified subject
     * @param preferredUsername verified {@code preferred_username}, or {@code null}
     */
    private record Credential(String subject, String preferredUsername) {
    }

    private static Credential credential(Authentication auth) {
        if (auth instanceof JwtAuthenticationToken bearer && bearer.getToken().getExpiresAt().isAfter(Instant.now())) {
            return new Credential(bearer.getToken().getSubject(),
                    bearer.getToken().getClaimAsString(StandardClaimNames.PREFERRED_USERNAME));
        }
        if (auth != null && auth.getPrincipal() instanceof EditorialBrowserUser browser
                && browser.deadline.isAfter(Instant.now())) {
            return new Credential(browser.getSubject(), browser.getPreferredUsername());
        }
        throw denied();
    }

    @Override
    public Optional<UUID> currentEditor() {
        try {
            var credential = credential(SecurityContextHolder.getContext().getAuthentication());
            return identities.resolveActive(provider.issuer(), credential.subject(), credential.preferredUsername());
        } catch (AccessDeniedException denied) {
            return Optional.empty();
        }
    }

    Eligible eligible(Authentication auth) {
        var credential = credential(auth);
        Set<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
        boolean chief = roles.contains(CHIEF);
        var ids = roles.stream().filter(s -> s.startsWith(EDITOR)).map(s -> s.substring(EDITOR.length())).collect(Collectors.toSet());
        if ((!chief && ids.isEmpty())
                || identities.resolveActive(provider.issuer(), credential.subject(), credential.preferredUsername()).isEmpty()) {
            throw denied();
        }
        var resources = chief ? Map.<String, String>of() : publications.registered(ids);
        if (!chief && resources.isEmpty()) {
            throw denied();
        }
        return new Eligible(chief, resources);
    }

    /** Chief status from the verified roles alone: no UMA exchange, as display names need no publication grants. */
    @Override
    public boolean chief() {
        return eligible(SecurityContextHolder.getContext().getAuthentication()).chief();
    }

    @Override
    public EditorialScope.Grants current(Operation operation) {
        Objects.requireNonNull(operation);
        var auth = SecurityContextHolder.getContext().getAuthentication();
        var eligible = eligible(auth);
        if (eligible.chief) {
            return new EditorialScope.Grants(true, Set.of());
        }
        var scope = scope(operation);
        Object permissions;
        if (auth instanceof JwtAuthenticationToken jwt) {
            var authorization = jwt.getToken().getClaims().get("authorization");
            if (!(authorization instanceof Map<?, ?> claims)) {
                throw denied();
            }
            permissions = claims.get("permissions");
        } else {
            var form = new LinkedMultiValueMap<String, String>();
            form.add("grant_type", "urn:ietf:params:oauth:grant-type:uma-ticket");
            form.add("audience", provider.audience());
            form.add("response_mode", "permissions");
            eligible.resources.values().forEach(id -> form.add("permission", id + "#" + scope));
            try {
                permissions = client.post().uri(tokenUri()).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .headers(h -> h.setBearerAuth(((EditorialBrowserUser) auth.getPrincipal()).accessToken))
                        .body(form).retrieve().body(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                        });
            } catch (HttpClientErrorException refused) {
                // Keycloak refuses the ticket exchange when no policy grants the requested scopes: no grants.
                permissions = List.of();
            } catch (RestClientException failure) {
                throw new UnavailableException();
            }
        }
        if (!(permissions instanceof List<?> list)) {
            throw denied();
        }
        var granted = new HashSet<String>();
        for (var entry : list) {
            if (entry instanceof Map<?, ?> permission && permission.get("rsid") instanceof String id
                    && permission.get("scopes") instanceof List<?> scopes && scopes.contains(scope)) {
                granted.add(id);
            }
        }
        var ids = eligible.resources.entrySet().stream().filter(e -> granted.contains(e.getValue()))
                .map(Map.Entry::getKey).collect(Collectors.toUnmodifiableSet());
        return new EditorialScope.Grants(false, ids);
    }

    /**
     * Requests an UMA permission ticket for the caller's eligible publication resources and the operation only; the
     * requested record is never inspected.
     * @throws UnavailableException when the Protection API cannot issue a usable ticket
     */
    String ticket(Eligible eligible, Operation operation) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        try {
            var pat = client.post().uri(tokenUri()).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .headers(h -> h.setBasicAuth(provider.audience(), provider.protection.getClientSecret()))
                    .body(form).retrieve().body(Map.class);
            if (pat == null || !(pat.get("access_token") instanceof String token) || token.isBlank()) {
                throw new UnavailableException();
            }
            var request = eligible.resources.values().stream().map(id -> Map.of(
                    "resource_id", id, "resource_scopes", List.of(scope(operation)))).toList();
            var result = client.post().uri(provider.issuer() + "/authz/protection/permission")
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(h -> h.setBearerAuth(token)).body(request).retrieve().body(Map.class);
            if (result == null || !(result.get("ticket") instanceof String ticket) || !ticket.matches("[A-Za-z0-9._~-]+")) {
                throw new UnavailableException();
            }
            return ticket;
        } catch (RestClientException failure) {
            throw new UnavailableException();
        }
    }

    private String tokenUri() {
        // Without the browser registration Keycloak cannot be reached; report that instead of a NullPointerException.
        var registration = provider.findByRegistrationId("editorial");
        if (registration == null) {
            throw new UnavailableException();
        }
        return registration.getProviderDetails().getTokenUri();
    }

    private static String scope(Operation op) {
        return op == Operation.READ ? "publication:read" : "publication:write";
    }

    static AccessDeniedException denied() {
        return new AccessDeniedException("Editorial access denied");
    }
}
