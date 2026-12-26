/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.systeminformation;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.util.Optional;
import java.util.function.Function;

/**
 * Tells the use cases of the system information who the caller is (ADR-059): the caller of an admin page is an admin if
 * the security context holds the authority {@code torg.system-information.admin-authority}, which is
 * {@code ROLE_ADMIN} in the Torg Codex (ADR-064). Web adapters ask this class instead of reading the granted
 * authorities themselves (single mechanism, constitution V).
 */
public class CodexSystemInformationCallers {
    private final String adminAuthority;
    private final Function<Authentication, Optional<String>> profileNames;

    /** @param properties the configuration with the authority of the admins. */
    public CodexSystemInformationCallers(final TorgSystemInformationProperties properties) {
        this(properties, authentication -> Optional.empty());
    }

    /**
     * @param properties   the configuration with the authority of the admins.
     * @param profileNames the name in the user profile of a caller (ADR-064); empty without profile.
     */
    public CodexSystemInformationCallers(final TorgSystemInformationProperties properties,
                                         final Function<Authentication, Optional<String>> profileNames) {
        this.adminAuthority = properties.getAdminAuthority();
        this.profileNames = profileNames;
    }

    /** @return the caller of the current request; a caller without a login is no admin. */
    public SystemInformationCaller current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken
                || !authentication.isAuthenticated()) {
            return new SystemInformationCaller("anonymous", false);
        }
        // The authority names come as strings: the architecture rule keeps GrantedAuthority out of this package
        // (constitution V), and the admin authority has nothing to do with the ownership of products.
        boolean admin = AuthorityUtils.authorityListToSet(authentication.getAuthorities()).contains(adminAuthority);
        return new SystemInformationCaller(authorName(authentication), admin);
    }

    /**
     * The author of a message (ADR-059, ADR-064): the name of the user profile, exactly as in the profile pages; a
     * caller without a profile, or with a blank profile name, is named by {@link #displayName(Authentication)}.
     *
     * @param authentication the authenticated caller.
     * @return the name of the author.
     */
    public String authorName(final Authentication authentication) {
        return profileNames.apply(authentication).filter(name -> !name.isBlank())
                .orElseGet(() -> displayName(authentication));
    }

    /**
     * The display name of the author (ADR-059): the user name of the login ({@code preferred_username}), else the full
     * name, else the principal name, which is the opaque subject for an OpenID Connect login.
     */
    static String displayName(final Authentication authentication) {
        if (authentication.getPrincipal() instanceof OidcUser user) {
            if (hasText(user.getPreferredUsername())) {
                return user.getPreferredUsername();
            }
            if (hasText(user.getFullName())) {
                return user.getFullName();
            }
        }
        return authentication.getName();
    }

    private static boolean hasText(final String value) {
        return value != null && !value.isBlank();
    }
}
