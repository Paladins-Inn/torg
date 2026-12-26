/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialActorPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The editorial grants of the caller from the roles of its Keycloak groups (ADR-025): the chief editor covers every
 * record, an editor exactly the publications of its {@code ROLE_EDITOR_<codex-id>} roles, for reading and writing.
 */
@RequiredArgsConstructor
public class KeycloakEditorialPermissions implements EditorialPermissionsPort, EditorialActorPort {
    private static final String CHIEF = "ROLE_CHIEF_EDITOR";
    private static final String EDITOR = "ROLE_EDITOR_";
    private final EditorialProvider provider;
    private final EditorialIdentityPort identities;
    private final EditorialRoleGroups groups;

    /**
     * @param claims the claims of a verified token.
     * @return the editorial roles of the token's Keycloak groups (ADR-025).
     */
    Collection<GrantedAuthority> roles(Map<String, Object> claims) {
        return groups.roles(claims);
    }

    /**
     * The editorial standing of a caller.
     *
     * @param chief    whether the caller is the chief editor.
     * @param codexIds the Codex IDs of the publications of the caller's editor roles.
     */
    record Eligible(boolean chief, Set<String> codexIds) {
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
        var ids = roles.stream().filter(s -> s.startsWith(EDITOR)).map(s -> s.substring(EDITOR.length()))
                .collect(Collectors.toUnmodifiableSet());
        if ((!chief && ids.isEmpty())
                || identities.resolveActive(provider.issuer(), credential.subject(), credential.preferredUsername()).isEmpty()) {
            throw denied();
        }
        return new Eligible(chief, chief ? Set.of() : ids);
    }

    @Override
    public boolean chief() {
        return eligible(SecurityContextHolder.getContext().getAuthentication()).chief();
    }

    /** The groups grant reading and writing alike. */
    @Override
    public EditorialScope.Grants current() {
        var eligible = eligible(SecurityContextHolder.getContext().getAuthentication());
        return new EditorialScope.Grants(eligible.chief(), eligible.codexIds());
    }

    static AccessDeniedException denied() {
        return new AccessDeniedException("Editorial access denied");
    }
}
