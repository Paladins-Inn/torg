/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.security.DriveThruReaderAuthentication;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationToken;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;
import java.util.UUID;

/**
 * Reads the sign-in of the one security context of the Torg Codex (ADR-064). The Torg Codex knows two ways to sign in
 * with a browser: OpenID Connect (OIDC), which has a user profile, and the DriveThruRPG key, which has none. The admin
 * API also accepts a bearer token and a profile API key. Only these profile credentials reach the admin surfaces; the
 * DriveThruRPG sign-in never does, and editorial roles never grant reader ownership.
 *
 * <p>The class lives in {@code api.security}, the only package that reads granted authorities (constitution V).</p>
 */
public final class CodexSignIns {
    private CodexSignIns() {
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return whether it is an OIDC sign-in of the browser.
     */
    public static boolean browserSso(final Authentication authentication) {
        return authentication instanceof OAuth2AuthenticationToken token && token.isAuthenticated()
                && token.getPrincipal() instanceof OidcUser;
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return whether the sign-in carries a DriveThruRPG library: the sign-in with the DriveThruRPG key or an OIDC
     *         sign-in with the key of the user profile ({@link CodexReaderOidcAuthentication}).
     */
    public static boolean readerLibrary(final Authentication authentication) {
        return authentication instanceof DriveThruReaderAuthentication reader && reader.isAuthenticated()
                && reader.readerDetails() != null;
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return whether it is a profile credential: an OIDC sign-in, a bearer token, or a profile API key, also with the
     *         ownership of the stored DriveThruRPG key at the MCP server ({@link CodexMcpReaderAuthentication}).
     */
    public static boolean profileCredential(final Authentication authentication) {
        return browserSso(authentication)
                || authentication instanceof JwtAuthenticationToken jwt && jwt.isAuthenticated()
                || authentication instanceof ApiKeyAuthenticationToken key && key.isAuthenticated()
                || authentication instanceof CodexMcpReaderAuthentication reader && reader.isAuthenticated();
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return the id of the user profile of a profile credential; empty for every other sign-in.
     */
    public static Optional<UUID> profileId(final Authentication authentication) {
        if (!profileCredential(authentication)) {
            return Optional.empty();
        }
        return authentication.getAuthorities().stream()
                .filter(UserProfileAuthority.class::isInstance).map(UserProfileAuthority.class::cast)
                .map(UserProfileAuthority::profileId).findFirst();
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return whether a profile credential carries the role {@code admin}.
     */
    public static boolean admin(final Authentication authentication) {
        return profileId(authentication).isPresent() && has(authentication, CodexRoles.ADMIN);
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return whether a profile credential carries the role {@code chief-editor} or an {@code editors/<codex-id>}.
     */
    public static boolean editorial(final Authentication authentication) {
        return profileId(authentication).isPresent() && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> CodexRoles.CHIEF_EDITOR.equals(a) || a != null && a.startsWith(CodexRoles.EDITOR_PREFIX));
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return whether a profile credential carries the role {@code chief-editor}.
     */
    public static boolean chiefEditor(final Authentication authentication) {
        return profileId(authentication).isPresent() && has(authentication, CodexRoles.CHIEF_EDITOR);
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return whether the caller signed in at all (anonymous visitors did not).
     */
    public static boolean signedIn(final Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    /**
     * @param authentication an OIDC sign-in of the browser.
     * @return the name to show: the {@code preferred_username}, else the full name, else the name of the principal.
     */
    public static String userName(final Authentication authentication) {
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

    private static boolean has(final Authentication authentication, final String authority) {
        return authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(authority::equals);
    }

    private static boolean hasText(final String value) {
        return value != null && !value.isBlank();
    }
}
