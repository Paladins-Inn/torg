/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.security;

import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerClassifier;
import de.paladinsinn.torg.core.mcp.api.McpCallerKind;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationToken;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import java.util.List;
import java.util.Optional;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;

/**
 * Resolves the caller of an MCP request from its authentication (ADR-070). The classifiers of the application come
 * first; then a profile API key, a bearer token, and any other authentication. The rate key names the profile, the
 * client address, or the name of the principal, never a credential.
 */
public class McpCallers {
    private final List<McpCallerClassifier> classifiers;

    /**
     * @param classifiers the classifiers of the application, in their order.
     */
    public McpCallers(final List<McpCallerClassifier> classifiers) {
        this.classifiers = List.copyOf(classifiers);
    }

    /**
     * @param authentication the authentication of the request; {@code null} without one.
     * @param clientAddress  the address of the client, for the rate key of an anonymous caller.
     * @return the caller.
     */
    public McpCaller resolve(final Authentication authentication, final String clientAddress) {
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken
                || !authentication.isAuthenticated()) {
            return new McpCaller(McpCallerKind.ANONYMOUS, authentication, "anonymous:" + clientAddress);
        }
        for (McpCallerClassifier classifier : classifiers) {
            Optional<McpCaller> caller = classifier.classify(authentication);
            if (caller.isPresent()) {
                return caller.get();
            }
        }
        if (authentication instanceof ApiKeyAuthenticationToken token) {
            return new McpCaller(McpCallerKind.API_KEY, authentication, "profile:" + token.getPrincipal().profileId());
        }
        McpCallerKind kind = authentication instanceof AbstractOAuth2TokenAuthenticationToken<?>
                ? McpCallerKind.OIDC : McpCallerKind.OTHER;
        String rateKey = UserProfileAuthority.activeProfileId(authentication.getAuthorities())
                .map(id -> "profile:" + id).orElseGet(() -> "principal:" + authentication.getName());
        return new McpCaller(kind, authentication, rateKey);
    }
}
