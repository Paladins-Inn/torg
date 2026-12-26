/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * The single production component that derives which product/codex ids the current request's
 * caller owns, for content-censoring purposes (constitution Principle V,
 * feature {@code 001-unify-censoring-authorization}).
 *
 * <p>Resolves ownership exclusively from {@code ROLE_<codex-id>} {@link GrantedAuthority} entries
 * on the current {@link SecurityContextHolder} {@link Authentication}, independent of the concrete
 * authentication method or principal type that populated it (DriveThruRPG API key today; any
 * future method, e.g. OIDC/Keycloak, transparently supported without further change here, because
 * this reads only the {@link GrantedAuthority} abstraction, not a principal-specific type).
 *
 * <p>This is the correct, principal-type-agnostic logic previously implemented only in the
 * never-wired {@code SecuredMarkupService}; it is the sole collaborator through which
 * {@link CurrentUserCensorFactory} determines product ownership.
 *
 * <p>It also implements the application's {@link CallerProductsPort} (ADR-019): {@link #current()}
 * returns the caller's effective ownership, which always includes the free tier, for the
 * domain-level entry access decisions. Composition wires it through that interface type only.
 */
@Component
public class ProductOwnershipResolver implements CallerProductsPort {

    private static final String ROLE_PREFIX = "ROLE_";

    /**
     * @return the set of codex ids ({@code ROLE_} prefix stripped) the current request's caller
     *         owns; never {@code null}; empty if there is no authenticated caller or no matching
     *         authorities. The returned set is unmodifiable.
     */
    public Set<String> resolve() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Set.of();
        }

        // A locked or closed user profile owns nothing, even if its session still carries the ownership (ADR-064).
        if (authentication.getAuthorities().stream().anyMatch(
                authority -> authority instanceof UserProfileAuthority profile && !profile.active())) {
            return Set.of();
        }

        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith(ROLE_PREFIX))
                // Editorial and administrative roles never grant reader ownership (ADR-064, constitution V).
                .filter(authority -> !CodexRoles.isRole(authority))
                .map(authority -> authority.substring(ROLE_PREFIX.length()))
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * @return the effective products of the current request's caller: the resolved codex ids
     *         united with the free tier ({@link OwnedProducts#FREE_TIER})
     */
    @Override
    public OwnedProducts current() {
        return OwnedProducts.of(resolve());
    }
}
