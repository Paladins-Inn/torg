/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Represents an unauthenticated / anonymous visitor of the Torg Codex.
 *
 * <p>This principal is used as the Spring Security <em>anonymous</em> user so that
 * even non-logged-in users automatically own the free {@code core-rulebook} product.
 * As a result, the application's product-ownership resolver (which reads
 * {@code ROLE_<codex-id>} authorities from the {@code SecurityContext}) will
 * expose all core-rulebook content to anonymous visitors without requiring login.</p>
 *
 * <ul>
 *   <li>{@link #getUsername()} → {@value #USERNAME}</li>
 *   <li>{@link #getOwnedCodexIds()} → {@code ["core-rulebook"]}</li>
 *   <li>{@link #getAuthorities()} → {@code [ROLE_core-rulebook]}</li>
 * </ul>
 *
 * <p>Use the pre-built singleton {@link #INSTANCE} wherever this principal is needed.</p>
 */
public final class NotLoggedInUserDetails implements UserDetails {

    /** Display name shown for unauthenticated users. */
    public static final String USERNAME = "Not Logged In";

    /**
     * The single codex product accessible without a DriveThruRPG account.
     * All other products require login.
     */
    public static final String FREE_PRODUCT_ID = "core-rulebook";

    /** Singleton instance – reuse this instead of constructing new objects. */
    public static final NotLoggedInUserDetails INSTANCE = new NotLoggedInUserDetails();

    private static final List<GrantedAuthority> AUTHORITIES =
            List.of(new SimpleGrantedAuthority("ROLE_" + FREE_PRODUCT_ID));

    private static final List<String> OWNED_CODEX_IDS = List.of(FREE_PRODUCT_ID);

    /** Use {@link #INSTANCE} instead. */
    private NotLoggedInUserDetails() {}

    // -------------------------------------------------------------------------
    // UserDetails
    // -------------------------------------------------------------------------

    @Override
    public String getUsername() {
        return USERNAME;
    }

    /** Always {@code null} – no password-based authentication. */
    @Override
    public String getPassword() {
        return null;
    }

    /**
     * Returns {@code [ROLE_core-rulebook]}.
     *
     * <p>The application's product-ownership resolver reads these authorities to determine
     * which product-gated markup blocks are visible to the user.</p>
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return AUTHORITIES;
    }

    @Override public boolean isAccountNonExpired()     { return true; }
    @Override public boolean isAccountNonLocked()      { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled()               { return true; }

    // -------------------------------------------------------------------------
    // Torg Codex helpers
    // -------------------------------------------------------------------------

    /**
     * Returns a read-only list containing only {@value #FREE_PRODUCT_ID}.
     *
     * @return unmodifiable list of owned codex ids for anonymous users
     */
    public List<String> getOwnedCodexIds() {
        return OWNED_CODEX_IDS;
    }

    @Override
    public String toString() {
        return "NotLoggedInUserDetails{username='" + USERNAME + "', ownedCodexIds=" + OWNED_CODEX_IDS + "}";
    }
}

