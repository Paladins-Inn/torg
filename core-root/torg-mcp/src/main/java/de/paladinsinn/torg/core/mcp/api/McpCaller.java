/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import io.modelcontextprotocol.common.McpTransportContext;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/**
 * The caller of an MCP request (ADR-070): the kind of its credential, its authentication, and the key of its rate
 * limit. The filter chain resolves it once for each request; tools read it with {@link #from(McpTransportContext)}.
 *
 * @param kind           the kind of the credential.
 * @param authentication the authentication of the request; {@code null} for an anonymous caller without one.
 * @param rateKey        the key of the rate limit, for example the profile or the client address; never a credential.
 */
public record McpCaller(McpCallerKind kind, Authentication authentication, String rateKey) {
    /** The key of the caller in the transport context of the MCP server and in the attributes of the request. */
    public static final String CONTEXT_KEY = "torg.mcp.caller";

    /**
     * Validates the caller.
     */
    public McpCaller {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(rateKey, "rateKey");
        if (authentication == null && kind != McpCallerKind.ANONYMOUS) {
            throw new IllegalArgumentException("A caller with a credential needs its authentication.");
        }
    }

    /**
     * @param context the transport context of a tool call.
     * @return the caller that the filter chain resolved; empty outside an MCP request.
     */
    public static Optional<McpCaller> from(final McpTransportContext context) {
        return context.get(CONTEXT_KEY) instanceof McpCaller caller ? Optional.of(caller) : Optional.empty();
    }

    /**
     * @return whether the caller has a credential.
     */
    public boolean authenticated() {
        return kind != McpCallerKind.ANONYMOUS;
    }

    /**
     * @return the ID of the active user profile of the caller; empty without a profile and for a locked or closed one.
     */
    public Optional<UUID> activeProfileId() {
        return authentication == null ? Optional.empty()
                : UserProfileAuthority.activeProfileId(authentication.getAuthorities());
    }

    /**
     * @param roles the roles without the prefix {@code ROLE_}.
     * @return whether the caller has one of the roles; never for an anonymous caller.
     */
    public boolean hasAnyRole(final String... roles) {
        if (!authenticated()) {
            return false;
        }
        List<String> wanted = Arrays.stream(roles).map(role -> "ROLE_" + role).toList();
        return authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(wanted::contains);
    }
}
