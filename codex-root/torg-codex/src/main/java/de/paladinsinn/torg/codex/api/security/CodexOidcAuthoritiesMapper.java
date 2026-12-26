/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The authorities of an OIDC sign-in of the Torg Codex (ADR-064). It runs the login mapper of torg-security, which
 * creates or synchronizes the user profile and adds the roles of the profile and the id of the profile. The roles of
 * the profile never become reader ownership.
 *
 * <p>It also reads the DriveThruRPG API key of the active profile of a sign-in ({@link #storedKey(Authentication)}).
 * The success handler of the sign-in hands the key to the asynchronous library load of the DriveThruRPG sign-in
 * (ADR-019, ADR-023), which adds the reader ownership {@code ROLE_<codex-id>} to the session in the background. The
 * mapper itself never loads the library.</p>
 *
 * <p>The mapper is no bean: the admin security chain sets it on {@code oauth2Login()}, so the login mapper of
 * torg-security stays the only {@link GrantedAuthoritiesMapper} bean. The key never reaches the log or the session.</p>
 */
@Slf4j
public class CodexOidcAuthoritiesMapper implements GrantedAuthoritiesMapper {
    private final GrantedAuthoritiesMapper profiles;
    private final UserProfileQuery query;

    /**
     * @param profiles the login mapper of torg-security.
     * @param query    the query of the user profiles.
     */
    public CodexOidcAuthoritiesMapper(final GrantedAuthoritiesMapper profiles, final UserProfileQuery query) {
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.query = Objects.requireNonNull(query, "query");
    }

    @Override
    public Collection<? extends GrantedAuthority> mapAuthorities(
            final Collection<? extends GrantedAuthority> authorities) {
        return profiles.mapAuthorities(authorities);
    }

    /**
     * Reads the DriveThruRPG API key of the active user profile of an OIDC sign-in.
     *
     * @param signIn the OIDC sign-in with the authorities of this mapper.
     * @return the key; empty without a profile, an ID token, an active profile, or a stored key, and if the profile
     *         cannot be read.
     */
    public Optional<String> storedKey(final Authentication signIn) {
        Collection<? extends GrantedAuthority> mapped = signIn.getAuthorities();
        Optional<UUID> profileId = mapped.stream().filter(UserProfileAuthority.class::isInstance)
                .map(UserProfileAuthority.class::cast).map(UserProfileAuthority::profileId).findFirst();
        Optional<OidcIdToken> token = mapped.stream().filter(OidcUserAuthority.class::isInstance)
                .map(OidcUserAuthority.class::cast).map(OidcUserAuthority::getIdToken).findFirst();
        if (profileId.isEmpty() || token.isEmpty()) {
            return Optional.empty();
        }
        try {
            SecurityCaller caller = new SecurityCaller(profileId.get(), Objects.toString(token.get().getIssuer(), null),
                    token.get().getSubject(), Set.of());
            return query.findOwn(caller).filter(UserProfile::isActive)
                    .filter(UserProfile::hasDriveThruRpgApiKey).map(UserProfile::getDriveThruRpgApiKey)
                    .filter(stored -> !stored.isBlank());
        } catch (RuntimeException failure) {
            // Never the key, never the message of the failure: it may contain the credential.
            log.atWarn().addKeyValue("event.action", "sso-reader-ownership")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("DriveThruRPG key of the user profile not readable; the sign-in owns nothing.");
            return Optional.empty();
        }
    }
}
