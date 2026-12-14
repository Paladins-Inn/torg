/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.security.KeycloakGroupAuthoritiesMapper;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Objects;

/**
 * Turns a validated bearer token into the authentication of the REST API. The Keycloak groups of the token become
 * {@code ROLE_*} authorities with exactly the logic of the UI login ({@link KeycloakGroupAuthoritiesMapper}); the
 * principal is the {@code preferred_username} of the token (fallback: the subject), so the API and the UI see the
 * same namespace for the same user (ADR-007, ADR-043).
 */
public final class KeycloakGroupJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    /** The claim holding the user name. */
    public static final String PRINCIPAL_CLAIM = "preferred_username";

    private final KeycloakGroupAuthoritiesMapper mapper;

    /**
     * @param groupClaim the claim containing the Keycloak groups.
     */
    public KeycloakGroupJwtAuthenticationConverter(final String groupClaim) {
        this.mapper = new KeycloakGroupAuthoritiesMapper(Objects.requireNonNull(groupClaim, "groupClaim"));
    }

    @Override
    public AbstractAuthenticationToken convert(final Jwt jwt) {
        List<GrantedAuthority> authorities = mapper.mapAuthorities(List.of(new OAuth2UserAuthority(jwt.getClaims())))
                .stream()
                .map(GrantedAuthority::getAuthority).filter(Objects::nonNull)
                .filter(authority -> authority.startsWith(KeycloakGroupAuthoritiesMapper.ROLE_PREFIX))
                .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                .toList();

        String name = jwt.getClaimAsString(PRINCIPAL_CLAIM);
        return new JwtAuthenticationToken(jwt, authorities, name == null || name.isBlank() ? Objects.requireNonNull(jwt.getSubject()) : name);
    }
}
