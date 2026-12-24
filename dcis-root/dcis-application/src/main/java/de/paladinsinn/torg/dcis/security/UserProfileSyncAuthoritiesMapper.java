/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.SignedIn;
import de.paladinsinn.torg.dcis.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Starts the session of an OpenID Connect login (ADR-056): maps the Keycloak groups to roles
 * ({@link KeycloakGroupAuthoritiesMapper}), creates or synchronizes the user profile of the user
 * ({@link UserProfileLogin}), and adds the synchronized roles and the id of the profile ({@link UserProfileAuthority})
 * to the authorities of the session.
 *
 * <p>The identity provider leads: the profile takes the roles of the token, and the session gets the roles of the
 * profile. Only the login that creates the profile adds the role {@code HANDLER}, which the token does not carry yet;
 * a later login adds no role that the token does not carry. The mapper runs once per login, in the thread of the login request; it
 * starts no asynchronous work, so no security context has to be propagated.</p>
 *
 * <p>A login whose user name belongs to the profile of another identity fails with the OAuth2 error
 * {@value #USER_NAME_TAKEN}. If the profile cannot be stored for another reason, the login still succeeds with the
 * roles of the token only; the next login synchronizes the profile.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
public class UserProfileSyncAuthoritiesMapper implements GrantedAuthoritiesMapper {
    /** The OAuth2 error code of a login whose user name belongs to the profile of another identity. */
    public static final String USER_NAME_TAKEN = "user_name_taken";

    private final KeycloakGroupAuthoritiesMapper groups;
    private final UserProfileLogin login;
    private final String userNameAttribute;
    /** The IANA time zone id of the browser of the login request (ADR-044); empty if it is unknown. */
    private final Supplier<Optional<String>> browserTimeZone;

    /**
     * A mapper that does not know the time zone of the browser: a new profile gets UTC.
     *
     * @param groups            the mapper of the Keycloak groups.
     * @param login             the use case of the login.
     * @param userNameAttribute the claim of the user name.
     */
    public UserProfileSyncAuthoritiesMapper(final KeycloakGroupAuthoritiesMapper groups,
                                            final UserProfileLogin login, final String userNameAttribute) {
        this(groups, login, userNameAttribute, Optional::empty);
    }

    /**
     * @param groups            the mapper of the Keycloak groups.
     * @param login             the use case of the login.
     * @param userNameAttribute the claim of the user name.
     * @param browserTimeZone   the time zone of the browser of the current login request, read when a login creates
     *                          a profile (ADR-044); empty if the browser sent none.
     */
    public UserProfileSyncAuthoritiesMapper(final KeycloakGroupAuthoritiesMapper groups,
                                            final UserProfileLogin login, final String userNameAttribute,
                                            final Supplier<Optional<String>> browserTimeZone) {
        this.groups = Objects.requireNonNull(groups, "groups");
        this.login = Objects.requireNonNull(login, "login");
        this.userNameAttribute = Objects.requireNonNull(userNameAttribute, "userNameAttribute");
        this.browserTimeZone = Objects.requireNonNull(browserTimeZone, "browserTimeZone");
    }

    @Override
    public Collection<? extends GrantedAuthority> mapAuthorities(
            final Collection<? extends GrantedAuthority> authorities) {
        Set<GrantedAuthority> result = new LinkedHashSet<>(groups.mapAuthorities(authorities));
        Optional<OidcUserAuthority> oidc = authorities.stream()
                .filter(OidcUserAuthority.class::isInstance).map(OidcUserAuthority.class::cast).findFirst();
        if (oidc.isEmpty()) {
            log.debug("No OpenID Connect login; the user profile is not synchronized.");
            return Set.copyOf(result);
        }

        Set<UserRole> roles;
        try {
            SignedIn signedIn = login.signIn(identity(oidc.get(), roleNames(result)));
            roles = signedIn.roles();
            // The id of the profile decides the ownership of the data of the user in this session (ADR-056).
            result.add(new UserProfileAuthority(signedIn.profileId()));
        } catch (UserNameTakenException taken) {
            // The user name is unique: a second identity never takes it over (ADR-056).
            throw new OAuth2AuthenticationException(new OAuth2Error(USER_NAME_TAKEN,
                    "The user name belongs to another account. Please contact an administrator.", null), taken);
        } catch (RuntimeException failure) {
            log.warn("User profile not synchronized at login; the session uses the roles of the token and owns "
                    + "nothing. reason={}",
                    failure.getMessage());
            roles = Set.of();
        }
        roles.forEach(role -> result.add(new SimpleGrantedAuthority(KeycloakGroupAuthoritiesMapper.ROLE_PREFIX
                + role.name())));
        log.debug("Session roles synchronized. roles={}", roles);
        return Set.copyOf(result);
    }

    private LoginIdentity identity(final OidcUserAuthority authority, final Set<String> roles) {
        OidcIdToken token = authority.getIdToken();
        OidcUserInfo info = authority.getUserInfo();
        String userName = claim(token, info, userNameAttribute);
        return new LoginIdentity(
                Objects.requireNonNull(token.getIssuer(), "issuer").toString(),
                token.getSubject(),
                userName == null || userName.isBlank() ? token.getSubject() : userName,
                claim(token, info, "name"),
                claim(token, info, "email"),
                roles,
                browserTimeZone.get().orElse(null));
    }

    private static String claim(final OidcIdToken token, final OidcUserInfo info, final String name) {
        String value = token.getClaimAsString(name);
        if (value == null && info != null) {
            value = info.getClaimAsString(name);
        }
        return value;
    }

    private static Set<String> roleNames(final Collection<GrantedAuthority> authorities) {
        return authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .filter(Objects::nonNull)
                .filter(authority -> authority.startsWith(KeycloakGroupAuthoritiesMapper.ROLE_PREFIX))
                .map(authority -> authority.substring(KeycloakGroupAuthoritiesMapper.ROLE_PREFIX.length()))
                .collect(Collectors.toUnmodifiableSet());
    }
}
