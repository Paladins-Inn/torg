/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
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

/**
 * Starts the session of an OpenID Connect login (ADR-056, ADR-064): maps the Keycloak groups to roles
 * ({@link RoleGroupAuthorities}), creates or synchronizes the user profile of the user
 * ({@link UserProfileLogin#signIn(LoginIdentity)}), and adds the roles of the profile and the id of the profile
 * ({@link UserProfileAuthority}) to the authorities of the session.
 *
 * <p>The identity provider leads: the profile takes the roles of the token, and the session gets the roles of the
 * profile. A locked or closed profile signs in without any role, but with its profile, so the user sees the own
 * profile. A login whose user name belongs to the profile of another identity fails with the OAuth2 error
 * {@value #USER_NAME_TAKEN}. If the profile is not available for another reason, the login still succeeds, but the session
 * has no role and owns nothing, because the profile may be locked; the next login synchronizes the profile.</p>
 *
 * <p>Spring Security uses a bean of this type for {@code oauth2Login()} without further wiring. The mapper runs once per
 * login, in the thread of the login request; it starts no asynchronous work, so no security context has to be
 * propagated.</p>
 */
@Slf4j
public class UserProfileLoginAuthoritiesMapper implements GrantedAuthoritiesMapper {
    /** The OAuth2 error code of a login whose user name belongs to the profile of another identity. */
    public static final String USER_NAME_TAKEN = "user_name_taken";
    /** The description of the error {@value #USER_NAME_TAKEN}; it names no user. */
    static final String USER_NAME_TAKEN_DESCRIPTION =
            "The user name belongs to another account. Please contact an administrator.";

    private final RoleGroupAuthorities groups;
    private final UserProfileLogin login;
    private final String userNameAttribute;
    private final LoginTimeZoneSource browserTimeZone;

    /**
     * @param groups            the mapper of the Keycloak groups.
     * @param login             the use case of the login.
     * @param userNameAttribute the claim of the user name, usually {@code preferred_username}.
     * @param browserTimeZone   the time zone of the browser of the current login request (ADR-044).
     */
    public UserProfileLoginAuthoritiesMapper(final RoleGroupAuthorities groups, final UserProfileLogin login,
                                             final String userNameAttribute,
                                             final LoginTimeZoneSource browserTimeZone) {
        this.groups = Objects.requireNonNull(groups, "groups");
        this.login = Objects.requireNonNull(login, "login");
        this.userNameAttribute = Objects.requireNonNull(userNameAttribute, "userNameAttribute");
        this.browserTimeZone = Objects.requireNonNull(browserTimeZone, "browserTimeZone");
    }

    /**
     * @param cause the refused login.
     * @return the exception of a login whose user name belongs to the profile of another identity.
     */
    static OAuth2AuthenticationException userNameTaken(final UserNameTakenException cause) {
        return new OAuth2AuthenticationException(new OAuth2Error(USER_NAME_TAKEN, USER_NAME_TAKEN_DESCRIPTION, null),
                cause);
    }

    @Override
    public Collection<? extends GrantedAuthority> mapAuthorities(
            final Collection<? extends GrantedAuthority> authorities) {
        Set<GrantedAuthority> result = new LinkedHashSet<>(authorities);
        Set<String> tokenRoles = groups.rolesOfUsers(authorities);
        Optional<OidcUserAuthority> oidc = authorities.stream()
                .filter(OidcUserAuthority.class::isInstance).map(OidcUserAuthority.class::cast).findFirst();
        if (oidc.isEmpty()) {
            log.debug("No OpenID Connect login; the user profile is not synchronized.");
            result.addAll(groups.authoritiesOf(tokenRoles));
            return Set.copyOf(result);
        }

        try {
            LoginIdentity identity = identity(oidc.get(), tokenRoles);
            SignedIn signedIn = SignInAttempts.signIn(() -> login.signIn(identity));
            // The id of the profile decides the ownership of the profile in this session (ADR-056).
            result.add(new UserProfileAuthority(signedIn.profileId(), signedIn.active()));
            if (signedIn.active()) {
                result.addAll(groups.authoritiesOf(signedIn.roles()));
                log.debug("Session roles synchronized. roles={}", signedIn.roles().size());
            } else {
                log.info("Profile not active; the session has no role. profile={}", signedIn.profileId());
            }
        } catch (UserNameTakenException taken) {
            // The user name is unique: a second identity never takes it over (ADR-056).
            throw userNameTaken(taken);
        } catch (RuntimeException failure) {
            // Fail closed: the profile may be locked, and the session would keep the roles until its end (ADR-064).
            log.warn("User profile not synchronized at login; the session has no role and owns nothing until the next "
                    + "login. exceptionClass={}", failure.getClass().getName());
        }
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
                browserTimeZone.current().orElse(null));
    }

    private static String claim(final OidcIdToken token, final OidcUserInfo info, final String name) {
        String value = token.getClaimAsString(name);
        if (value == null && info != null) {
            value = info.getClaimAsString(name);
        }
        return value;
    }
}
