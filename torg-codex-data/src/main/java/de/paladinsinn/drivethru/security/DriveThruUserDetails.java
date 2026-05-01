/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.security;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import de.paladinsinn.drivethru.token.DrivethruToken;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;

/**
 * Spring Security {@link UserDetails} wrapping a DriveThruRPG bearer token.
 *
 * <p>The {@link #getUsername()} returns the DriveThruRPG {@code customers_id};
 * the {@link #getBearerToken()} and {@link #getToken()} methods expose the
 * token data for downstream API calls.</p>
 *
 * <p>The {@link #getOwnedCodexIds()} method provides a read-only list of
 * codex identifiers (e.g. {@code "core-rulebook"}) for all publications the
 * authenticated user owns on DriveThruRPG.</p>
 */
@RequiredArgsConstructor
@Getter
@ToString(onlyExplicitlyIncluded = true)
public class DriveThruUserDetails implements UserDetails {

    private static final GrantedAuthority ROLE_USER =
            new SimpleGrantedAuthority("ROLE_DRIVETHRU_USER");

    /** The validated DriveThruRPG token obtained from the API. */
    @ToString.Include
    private final DrivethruToken token;

    /**
     * Codex identifiers of all publications owned by this user on DriveThruRPG
     * (e.g. {@code "core-rulebook"}, {@code "sourcebook-aysle"}).
     *
     * <p>Populated at authentication time by looking up each owned DriveThruRPG
     * product ID in the {@code torg_publication} table.</p>
     */
    private final List<String> ownedCodexIds;

    // -------------------------------------------------------------------------
    // UserDetails
    // -------------------------------------------------------------------------

    @Override
    public String getUsername() {
        return token.getCustomerId();
    }

    /** Not used – authentication is API-key based, not password based. */
    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(ROLE_USER);
    }

    @Override public boolean isAccountNonExpired()  { return true; }
    @Override public boolean isAccountNonLocked()   { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled()            { return true; }

    // -------------------------------------------------------------------------
    // DriveThruRPG helpers
    // -------------------------------------------------------------------------

    /**
     * Returns the DriveThruRPG customer id (same as {@link #getUsername()}).
     *
     * @return customer id
     */
    public String getCustomerId() {
        return token.getCustomerId();
    }

    /**
     * Returns the {@code "Bearer <accessToken>"} string ready for the
     * {@code Authorization} header of subsequent DriveThruRPG API calls.
     *
     * @return bearer token header value
     */
    public String getBearerToken() {
        return token.getBearerToken();
    }

    /**
     * Returns a read-only list of codex identifiers for all publications this
     * user owns on DriveThruRPG (e.g. {@code "core-rulebook"}, {@code "sourcebook-aysle"}).
     *
     * @return unmodifiable list of owned codex ids; never {@code null}
     */
    public List<String> getOwnedCodexIds() {
        return Collections.unmodifiableList(ownedCodexIds);
    }
}

