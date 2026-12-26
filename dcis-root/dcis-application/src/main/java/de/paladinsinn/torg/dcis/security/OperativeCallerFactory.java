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

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Translates the Spring Security authentication into the framework-free {@link OperativeCaller}. The roles are the
 * {@code ROLE_*} authorities without the prefix, as the role catalogue of {@code torg-security} writes them (for example
 * {@code ROLE_JUDGE}, ADR-064). The id of the user profile of the caller comes from the profile authority of
 * {@code torg-security}; the DCIS wiring passes the function that reads it, because this package uses only the
 * framework-free packages of {@code torg-security} (constitution, section 1).
 *
 * @author klenkes74
 * @since 1.0.0
 */
public class OperativeCallerFactory {
    /** The prefix of the role authorities. */
    public static final String ROLE_PREFIX = "ROLE_";

    private final Function<Collection<? extends GrantedAuthority>, Optional<UUID>> profileIds;

    /**
     * @param profileIds reads the id of the user profile from the authorities of an authentication; empty if the
     *                   authentication carries no profile.
     */
    public OperativeCallerFactory(
            final Function<Collection<? extends GrantedAuthority>, Optional<UUID>> profileIds) {
        this.profileIds = Objects.requireNonNull(profileIds, "profileIds");
    }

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
                .filter(authority -> authority.startsWith(ROLE_PREFIX))
                .map(authority -> authority.substring(ROLE_PREFIX.length()))
                .collect(Collectors.toUnmodifiableSet());
        // Only torg-security puts the profile into the authentication, recognized by its type (ADR-056, ADR-064).
        UUID profileId = profileIds.apply(authentication.getAuthorities()).orElse(null);

        // The OIDC user of the UI, the JWT of the API, and the principal of an API key carry the claims iss and sub:
        // the immutable identity of the caller, which decides the ownership of a user profile (ADR-056).
        if (authentication.getPrincipal() instanceof ClaimAccessor claims) {
            return new OperativeCaller(authentication.getName(), roles,
                    claims.getClaimAsString(IdTokenClaimNames.ISS), claims.getClaimAsString(IdTokenClaimNames.SUB),
                    profileId);
        }
        return new OperativeCaller(authentication.getName(), roles, profileId);
    }
}
