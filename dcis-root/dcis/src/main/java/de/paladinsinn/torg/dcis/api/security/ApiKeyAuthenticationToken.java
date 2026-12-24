/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.dcis.security.KeycloakGroupAuthoritiesMapper;
import de.paladinsinn.torg.dcis.security.UserProfileAuthority;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * The authentication of a request to the REST API with an API key (ADR-061). It carries the roles stored in the user
 * profile of the key as {@code ROLE_*} authorities and the id of the profile as {@link UserProfileAuthority}, so the
 * request has exactly the permissions of the user. It never carries the key itself: the credentials are empty.
 */
public class ApiKeyAuthenticationToken extends AbstractAuthenticationToken {
    @Serial
    private static final long serialVersionUID = 1L;

    private final ApiKeyPrincipal principal;

    /**
     * @param signIn the result of the authentication of the key.
     */
    // Explicit constructor: it computes the authorities and passes them to super(...), which Lombok cannot express.
    public ApiKeyAuthenticationToken(final ApiKeySignIn signIn) {
        super(authorities(signIn));
        this.principal = new ApiKeyPrincipal(signIn.userName(), signIn.profileId(), signIn.keyId(), signIn.prefix(),
                signIn.issuer(), signIn.subject());
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        // The key never stays in the security context.
        return "";
    }

    @Override
    public ApiKeyPrincipal getPrincipal() {
        return principal;
    }

    @Override
    public boolean equals(final Object other) {
        // The comparison of the superclass includes the principal.
        return other instanceof ApiKeyAuthenticationToken token && super.equals(token);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), principal);
    }

    private static Collection<GrantedAuthority> authorities(final ApiKeySignIn signIn) {
        List<GrantedAuthority> result = new ArrayList<>();
        signIn.roles().stream().sorted()
                .forEach(role -> result.add(new SimpleGrantedAuthority(KeycloakGroupAuthoritiesMapper.ROLE_PREFIX
                        + role.name())));
        result.add(new UserProfileAuthority(signIn.profileId()));
        return result;
    }
}
