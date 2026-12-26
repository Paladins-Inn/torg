/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.ClaimAccessor;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Translates the Spring Security authentication into the framework-free {@link SecurityCaller} of the use cases
 * (ADR-064). The roles are the roles of the role catalogue whose authorities the authentication carries; other
 * authorities, for example the reader ownership {@code ROLE_<codex-id>} of the Torg Codex or {@code SCOPE_*}, are no
 * roles. The profile comes only from a {@link UserProfileAuthority}, recognized by its type; the identity comes from
 * the claims {@code iss} and {@code sub} of the principal (OIDC user, JWT, or {@link ApiKeyPrincipal}).
 */
public class SecurityCallerFactory {
    private final RoleCatalogue catalogue;

    /**
     * @param catalogue the role catalogue of the application.
     */
    public SecurityCallerFactory(final RoleCatalogue catalogue) {
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
    }

    /**
     * @param authentication the authentication of the current request; {@code null}, anonymous, or not authenticated
     *                       yields {@link SecurityCaller#anonymous()}.
     * @return the caller with its roles, its profile, and its identity.
     */
    public SecurityCaller from(final Authentication authentication) {
        if (authentication == null
                || authentication instanceof AnonymousAuthenticationToken
                || !authentication.isAuthenticated()) {
            return SecurityCaller.anonymous();
        }
        Set<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(catalogue::roleOfAuthority)
                .flatMap(Optional::stream)
                .collect(Collectors.toUnmodifiableSet());
        UUID profileId = authentication.getAuthorities().stream()
                .filter(UserProfileAuthority.class::isInstance)
                .map(UserProfileAuthority.class::cast)
                .map(UserProfileAuthority::profileId)
                .findFirst().orElse(null);
        if (authentication.getPrincipal() instanceof ClaimAccessor claims) {
            return new SecurityCaller(profileId, claims.getClaimAsString(IdTokenClaimNames.ISS),
                    claims.getClaimAsString(IdTokenClaimNames.SUB), roles);
        }
        return new SecurityCaller(profileId, null, null, roles);
    }
}
