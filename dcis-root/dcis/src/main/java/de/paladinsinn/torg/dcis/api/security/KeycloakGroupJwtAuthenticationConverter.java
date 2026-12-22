/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.security.BearerTokenProfileResolver;
import de.paladinsinn.torg.dcis.security.KeycloakGroupAuthoritiesMapper;
import de.paladinsinn.torg.dcis.security.UserProfileAuthority;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Turns a validated bearer token into the authentication of the REST API. The Keycloak groups of the token become
 * {@code ROLE_*} authorities with exactly the logic of the UI login ({@link KeycloakGroupAuthoritiesMapper}); the
 * principal is the {@code preferred_username} of the token (fallback: the subject), so the API and the UI see the
 * same user name for the same user (ADR-007, ADR-043).
 *
 * <p>With a {@link BearerTokenProfileResolver}, the converter also resolves the user profile of the token, just in time
 * (ADR-056): it creates or synchronizes the profile with the identity of the token (issuer, subject, user name, name,
 * email address, and roles) and adds the id of the profile as {@link UserProfileAuthority}. The roles of the request
 * come from the token only; the profile adds none, and no role is written to the identity provider. A token without
 * issuer or subject, or a profile that cannot be stored, leaves the request without a profile: it owns nothing.</p>
 */
public final class KeycloakGroupJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    /** The claim holding the user name. */
    public static final String PRINCIPAL_CLAIM = "preferred_username";

    /** The claim holding the display name. */
    static final String NAME_CLAIM = "name";
    /** The claim holding the email address. */
    static final String EMAIL_CLAIM = "email";

    private final KeycloakGroupAuthoritiesMapper mapper;
    private final BearerTokenProfileResolver profiles;

    /**
     * The role groups are top-level groups ({@code /admin}).
     *
     * @param groupClaim the claim containing the Keycloak groups.
     */
    public KeycloakGroupJwtAuthenticationConverter(final String groupClaim) {
        this(groupClaim, null);
    }

    /**
     * A group named like a role of a user profile counts only at its exact path, as at the login of the UI (ADR-056).
     *
     * @param groupClaim      the claim containing the Keycloak groups.
     * @param roleGroupParent the parent group of the role groups; {@code null} or blank for top-level groups.
     */
    public KeycloakGroupJwtAuthenticationConverter(final String groupClaim, final String roleGroupParent) {
        this(groupClaim, roleGroupParent, null);
    }

    /**
     * @param groupClaim      the claim containing the Keycloak groups.
     * @param roleGroupParent the parent group of the role groups; {@code null} or blank for top-level groups.
     * @param profiles        the resolver of the user profile of a token; {@code null} for requests without profile.
     */
    public KeycloakGroupJwtAuthenticationConverter(final String groupClaim, final String roleGroupParent,
                                                   final BearerTokenProfileResolver profiles) {
        this.mapper = new KeycloakGroupAuthoritiesMapper(Objects.requireNonNull(groupClaim, "groupClaim"),
                roleGroupParent);
        this.profiles = profiles;
    }

    @Override
    public AbstractAuthenticationToken convert(final Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>(
                mapper.mapAuthorities(List.of(new OAuth2UserAuthority(jwt.getClaims())))
                        .stream()
                        .map(GrantedAuthority::getAuthority).filter(Objects::nonNull)
                        .filter(authority -> authority.startsWith(KeycloakGroupAuthoritiesMapper.ROLE_PREFIX))
                        .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                        .toList());

        String claimed = jwt.getClaimAsString(PRINCIPAL_CLAIM);
        String name = claimed == null || claimed.isBlank() ? Objects.requireNonNull(jwt.getSubject()) : claimed;
        // A lambda, not a method reference: without resolver, the reference would fail on the null receiver.
        identity(jwt, name, authorities)
                .flatMap(identity -> profiles.resolve(identity))
                .ifPresent(profile -> authorities.add(new UserProfileAuthority(profile)));
        return new JwtAuthenticationToken(jwt, List.copyOf(authorities), name);
    }

    /**
     * @return the identity of the token for the resolution of its user profile; empty without resolver, issuer, or
     *         subject.
     */
    private Optional<LoginIdentity> identity(
            final Jwt jwt, final String userName, final List<GrantedAuthority> authorities) {
        String issuer = jwt.getClaimAsString("iss");
        String subject = jwt.getSubject();
        if (profiles == null || issuer == null || issuer.isBlank() || subject == null || subject.isBlank()) {
            return Optional.empty();
        }
        Set<String> roles = authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .map(authority -> authority.substring(KeycloakGroupAuthoritiesMapper.ROLE_PREFIX.length()))
                .collect(Collectors.toUnmodifiableSet());
        return Optional.of(new LoginIdentity(issuer, subject, userName, jwt.getClaimAsString(NAME_CLAIM),
                jwt.getClaimAsString(EMAIL_CLAIM), roles));
    }
}
