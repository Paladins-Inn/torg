/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruPublicationOwner;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The authorities of an OIDC sign-in of the Torg Codex (ADR-064). It first runs the login mapper of torg-security,
 * which creates or synchronizes the user profile and adds the roles of the profile and the id of the profile. If the
 * active profile holds a DriveThruRPG API key, it then resolves the reader ownership with the existing DriveThruRPG
 * authentication (ADR-019, ADR-023) and adds one {@code ROLE_<codex-id>} per owned publication, as a sign-in with the
 * key would. The roles of the profile never become reader ownership.
 *
 * <p>The mapper is no bean: the admin security chain sets it on {@code oauth2Login()}, so the login mapper of
 * torg-security stays the only {@link GrantedAuthoritiesMapper} bean. It runs once per sign-in in the thread of the
 * callback request. The key never leaves the mapper: it reaches neither the log nor the session; the session holds
 * only the resulting authorities. A rejected key or an unreachable DriveThruRPG lets the sign-in succeed without
 * ownership.</p>
 */
@Slf4j
public class CodexOidcAuthoritiesMapper implements GrantedAuthoritiesMapper {
    private static final String ROLE_PREFIX = "ROLE_";

    private final GrantedAuthoritiesMapper profiles;
    private final UserProfileQuery query;
    private final AuthenticationManager driveThru;

    /**
     * @param profiles  the login mapper of torg-security.
     * @param query     the query of the user profiles.
     * @param driveThru the DriveThruRPG authentication of the readers.
     */
    public CodexOidcAuthoritiesMapper(final GrantedAuthoritiesMapper profiles, final UserProfileQuery query,
                                      final AuthenticationManager driveThru) {
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.query = Objects.requireNonNull(query, "query");
        this.driveThru = Objects.requireNonNull(driveThru, "driveThru");
    }

    @Override
    public Collection<? extends GrantedAuthority> mapAuthorities(
            final Collection<? extends GrantedAuthority> authorities) {
        Collection<? extends GrantedAuthority> mapped = profiles.mapAuthorities(authorities);
        Optional<UUID> profileId = mapped.stream().filter(UserProfileAuthority.class::isInstance)
                .map(UserProfileAuthority.class::cast).map(UserProfileAuthority::profileId).findFirst();
        Optional<OidcIdToken> token = mapped.stream().filter(OidcUserAuthority.class::isInstance)
                .map(OidcUserAuthority.class::cast).map(OidcUserAuthority::getIdToken).findFirst();
        if (profileId.isEmpty() || token.isEmpty()) {
            return mapped;
        }
        List<String> owned = ownership(profileId.get(), token.get());
        if (owned.isEmpty()) {
            return mapped;
        }
        Set<GrantedAuthority> result = new LinkedHashSet<>(mapped);
        owned.stream().filter(id -> !CodexRoles.isRole(ROLE_PREFIX + id))
                .map(id -> new SimpleGrantedAuthority(ROLE_PREFIX + id)).forEach(result::add);
        log.atInfo().addKeyValue("event.action", "sso-reader-ownership").addKeyValue("ownedCodexIds", owned.size())
                .log("Reader ownership of the stored DriveThruRPG key added to the sign-in.");
        return Set.copyOf(result);
    }

    private List<String> ownership(final UUID profileId, final OidcIdToken token) {
        try {
            SecurityCaller caller = new SecurityCaller(profileId, Objects.toString(token.getIssuer(), null),
                    token.getSubject(), Set.of());
            Optional<String> key = query.findOwn(caller).filter(UserProfile::isActive)
                    .filter(UserProfile::hasDriveThruRpgApiKey).map(UserProfile::getDriveThruRpgApiKey)
                    .filter(stored -> !stored.isBlank());
            if (key.isEmpty()) {
                return List.of();
            }
            Authentication reader = driveThru.authenticate(ApiKeyAuthenticationToken.unauthenticated(key.get().strip()));
            return reader.getPrincipal() instanceof DriveThruPublicationOwner owner ? owner.ownedCodexIds() : List.of();
        } catch (RuntimeException failure) {
            // Never the key, never the message of the failure: it may contain the credential.
            log.atWarn().addKeyValue("event.action", "sso-reader-ownership")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("Reader ownership of the stored DriveThruRPG key not resolved; the sign-in owns nothing.");
            return List.of();
        }
    }
}
