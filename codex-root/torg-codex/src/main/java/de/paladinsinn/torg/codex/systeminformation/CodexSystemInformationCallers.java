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

/**
 * Tells the use cases of the system information who the caller is (ADR-059): the caller of an admin page is an admin if
 * the security context holds the authority {@code torg.system-information.admin-authority}, which is
 * {@code ROLE_CHIEF_EDITOR} in the Torg Codex (ADR-007). Web adapters ask this class instead of reading the granted
 * authorities themselves (single mechanism, constitution V).
 */
public class CodexSystemInformationCallers {
    private final String adminAuthority;

    /** @param properties the configuration with the authority of the admins. */
    public CodexSystemInformationCallers(final TorgSystemInformationProperties properties) {
        this.adminAuthority = properties.getAdminAuthority();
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
        return new SystemInformationCaller(displayName(authentication), admin);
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
