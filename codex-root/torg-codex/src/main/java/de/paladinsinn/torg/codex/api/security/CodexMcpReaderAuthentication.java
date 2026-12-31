/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationToken;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.io.Serial;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * An MCP caller with a profile API key whose user profile stores a DriveThruRPG key (ADR-070). It keeps the principal
 * and the authorities of the profile API key and adds one {@code ROLE_<codex-id>} for each owned publication, like
 * {@link CodexReaderOidcAuthentication} does for the web sign-in. The censoring therefore keeps deciding only on the
 * authorities (constitution V). An owned id that looks like a role of the role catalogue is never added: editorial
 * roles never come from ownership (ADR-025).
 *
 * <p>A bearer token keeps its own type: the chain adds the ownership to a new {@code JwtAuthenticationToken}.</p>
 */
public final class CodexMcpReaderAuthentication extends AbstractAuthenticationToken {
    @Serial
    private static final long serialVersionUID = 1L;
    private static final String ROLE_PREFIX = "ROLE_";

    /** The profile API key of the caller. */
    private final ApiKeyAuthenticationToken key;

    private CodexMcpReaderAuthentication(final ApiKeyAuthenticationToken key,
                                         final Collection<GrantedAuthority> authorities) {
        super(authorities);
        this.key = key;
        setDetails(key.getDetails());
        setAuthenticated(key.isAuthenticated());
    }

    /**
     * @param key      the profile API key of the caller.
     * @param codexIds the codex ids of the owned publications.
     * @return the caller with the ownership.
     */
    public static CodexMcpReaderAuthentication of(final ApiKeyAuthenticationToken key, final Set<String> codexIds) {
        Objects.requireNonNull(key, "key");
        return new CodexMcpReaderAuthentication(key, ownership(key.getAuthorities(), codexIds));
    }

    /**
     * @param authorities the authorities of the credential.
     * @param codexIds    the codex ids of the owned publications.
     * @return the authorities plus one {@code ROLE_<codex-id>} per owned publication that is no role.
     */
    static List<GrantedAuthority> ownership(final Collection<? extends GrantedAuthority> authorities,
                                            final Set<String> codexIds) {
        Set<GrantedAuthority> result = new LinkedHashSet<>(authorities);
        codexIds.stream().sorted().map(id -> ROLE_PREFIX + id).filter(role -> !CodexRoles.isRole(role))
                .map(SimpleGrantedAuthority::new).forEach(result::add);
        return List.copyOf(result);
    }

    /**
     * @return the profile API key of the caller.
     */
    public ApiKeyAuthenticationToken key() {
        return key;
    }

    @Override
    public Object getCredentials() {
        // The key never stays in the security context.
        return "";
    }

    @Override
    public Object getPrincipal() {
        return key.getPrincipal();
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof CodexMcpReaderAuthentication that && super.equals(that) && key.equals(that.key);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), key);
    }
}
