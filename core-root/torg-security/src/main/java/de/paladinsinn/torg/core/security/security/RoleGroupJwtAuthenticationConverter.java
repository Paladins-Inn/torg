/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Turns a validated bearer token into the authentication of a REST API (ADR-007, ADR-064). The Keycloak groups of the
 * token become role authorities with exactly the logic of the web login ({@link RoleGroupAuthorities}); the principal
 * name is the {@code preferred_username} of the token (fallback: the subject).
 *
 * <p>With a {@link BearerTokenProfileResolver}, the converter also resolves the user profile of the token (ADR-056) and
 * adds its id as {@link UserProfileAuthority}. The roles of the request come from the token only. A locked or closed
 * profile gets no role. A token without issuer or subject, or a profile that cannot be stored, leaves the request
 * without a profile: it owns nothing. An application sets the converter with
 * {@code oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter)))}.</p>
 */
public class RoleGroupJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    /** The claim holding the user name. */
    public static final String PRINCIPAL_CLAIM = "preferred_username";
    /** The claim holding the display name. */
    static final String NAME_CLAIM = "name";
    /** The claim holding the email address. */
    static final String EMAIL_CLAIM = "email";

    private final RoleGroupAuthorities groups;
    private final BearerTokenProfileResolver profiles;

    /**
     * @param groups   the mapper of the Keycloak groups.
     * @param profiles the resolver of the user profiles; {@code null} for requests without profile.
     */
    public RoleGroupJwtAuthenticationConverter(final RoleGroupAuthorities groups,
                                               final BearerTokenProfileResolver profiles) {
        this.groups = Objects.requireNonNull(groups, "groups");
        this.profiles = profiles;
    }

    @Override
    public AbstractAuthenticationToken convert(final Jwt jwt) {
        Set<String> roles = groups.rolesOf(jwt.getClaims());
        String claimed = jwt.getClaimAsString(PRINCIPAL_CLAIM);
        String name = claimed == null || claimed.isBlank() ? Objects.requireNonNull(jwt.getSubject()) : claimed;

        List<GrantedAuthority> authorities = new ArrayList<>();
        // A lambda, not a method reference: without resolver, the reference would fail on the null receiver.
        Optional<SignedIn> profile = identity(jwt, name, roles).flatMap(identity -> profiles.resolve(identity));
        if (profile.isPresent()) {
            authorities.add(new UserProfileAuthority(profile.get().profileId(), profile.get().active()));
        }
        if (profile.map(SignedIn::active).orElse(true)) {
            authorities.addAll(groups.authoritiesOf(roles));
        }
        return new JwtAuthenticationToken(jwt, List.copyOf(authorities), name);
    }

    /**
     * @return the identity of the token for the resolution of its user profile; empty without resolver, issuer, or
     *         subject.
     */
    private Optional<LoginIdentity> identity(final Jwt jwt, final String userName, final Set<String> roles) {
        String issuer = jwt.getClaimAsString("iss");
        String subject = jwt.getSubject();
        if (profiles == null || issuer == null || issuer.isBlank() || subject == null || subject.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new LoginIdentity(issuer, subject, userName, jwt.getClaimAsString(NAME_CLAIM),
                jwt.getClaimAsString(EMAIL_CLAIM), roles, null));
    }
}
