/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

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
 *   <li>{@link #ownedCodexIds()} → {@code ["core-rulebook"]}</li>
 *   <li>{@link #getAuthorities()} → {@code [ROLE_core-rulebook]}</li>
 * </ul>
 *
 * <p>Use the pre-built singleton {@link #INSTANCE} wherever this principal is needed.</p>
 */
@NullMarked
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class NotLoggedInUserDetails implements UserDetails, DriveThruPublicationOwner {

    /** Display name shown for unauthenticated users. */
    public static final String USERNAME = "Not Logged In";

    /**
     * The single codex product accessible without a DriveThruRPG account; the domain free tier
     * {@link OwnedProducts#FREE_TIER}. All other products require login.
     */
    public static final String FREE_PRODUCT_ID = OwnedProducts.FREE_TIER;

    /** Singleton instance – reuse this instead of constructing new objects. */
    public static final NotLoggedInUserDetails INSTANCE = new NotLoggedInUserDetails();

    private static final List<GrantedAuthority> AUTHORITIES =
            List.of(new SimpleGrantedAuthority("ROLE_" + FREE_PRODUCT_ID));

    private static final List<String> OWNED_CODEX_IDS = List.of(FREE_PRODUCT_ID);

    // -------------------------------------------------------------------------
    // UserDetails
    // -------------------------------------------------------------------------

    @Override
    public String getUsername() {
        return USERNAME;
    }

    /** Always {@code null} – no password-based authentication. */
    @Override
    public @Nullable String getPassword() {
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

    // -------------------------------------------------------------------------
    // Torg Codex helpers
    // -------------------------------------------------------------------------

    @Override
    public List<String> ownedCodexIds() {
        return OWNED_CODEX_IDS;
    }

    @Override
    public String toString() {
        return "NotLoggedInUserDetails{username='" + USERNAME + "', ownedCodexIds=" + OWNED_CODEX_IDS + "}";
    }
}
