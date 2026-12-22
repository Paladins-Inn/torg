/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.ClaimAccessor;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Translates the Spring Security authentication into the framework-free {@link OperativeCaller}, with the id of the
 * user profile of the caller ({@link UserProfileAuthority}).
 *
 * @author klenkes74
 * @since 1.0.0
 */
public final class OperativeCallerFactory {
    /**
     * @param authentication the authentication of the current request; {@code null}, anonymous or not authenticated
     *                       yields {@link OperativeCaller#anonymous()}.
     * @return the caller with its roles (without {@code ROLE_} prefix).
     */
    public OperativeCaller from(final Authentication authentication) {
        if (authentication == null
                || authentication instanceof AnonymousAuthenticationToken
                || !authentication.isAuthenticated()) {
            return OperativeCaller.anonymous();
        }

        Set<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(Objects::nonNull)
                .filter(authority -> authority.startsWith(KeycloakGroupAuthoritiesMapper.ROLE_PREFIX))
                .map(authority -> authority.substring(KeycloakGroupAuthoritiesMapper.ROLE_PREFIX.length()))
                .collect(Collectors.toUnmodifiableSet());
        // Only the DCIS puts the profile into the authentication, recognized by its type (ADR-056).
        UUID profileId = authentication.getAuthorities().stream()
                .filter(UserProfileAuthority.class::isInstance)
                .map(UserProfileAuthority.class::cast)
                .map(UserProfileAuthority::profileId)
                .findFirst().orElse(null);

        // The OIDC user of the UI and the JWT of the API both carry the claims iss and sub: the immutable identity
        // of the caller, which decides the ownership of a user profile (ADR-056).
        if (authentication.getPrincipal() instanceof ClaimAccessor claims) {
            return new OperativeCaller(authentication.getName(), roles,
                    claims.getClaimAsString(IdTokenClaimNames.ISS), claims.getClaimAsString(IdTokenClaimNames.SUB),
                    profileId);
        }
        return new OperativeCaller(authentication.getName(), roles, profileId);
    }
}
