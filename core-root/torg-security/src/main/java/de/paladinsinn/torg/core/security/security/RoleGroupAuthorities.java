/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Maps the Keycloak group claim of a login or a token to the roles of the role catalogue (RBAC, ADR-007, ADR-064).
 *
 * <p>The mapping uses a closed list ({@link RoleGroupMapping}): only the group at the exact path of a role grants it,
 * compared case-sensitively and without trimming; every other group grants nothing. A role becomes the authority of
 * the role catalogue ({@link RoleCatalogue#authorityOf(String)}), for example {@code ROLE_CHIEF_EDITOR} or
 * {@code ROLE_EDITOR_CORE}. It is deliberately no {@code GrantedAuthoritiesMapper}: Spring Security takes any bean of
 * that type for {@code oauth2Login()}, and the login mapper is {@link UserProfileLoginAuthoritiesMapper}.</p>
 */
@Slf4j
public class RoleGroupAuthorities {
    private final RoleGroupMapping mapping;
    private final String groupClaim;

    /**
     * @param mapping    the role groups of the application.
     * @param groupClaim the claim with the full paths of the groups ({@code kp.sso.groups-claim}).
     */
    public RoleGroupAuthorities(final RoleGroupMapping mapping, final String groupClaim) {
        this.mapping = Objects.requireNonNull(mapping, "mapping");
        this.groupClaim = Objects.requireNonNull(groupClaim, "groupClaim");
    }

    /**
     * @return the role catalogue.
     */
    public RoleCatalogue catalogue() {
        return mapping.catalogue();
    }

    /**
     * @param claims the claims of a token or the attributes of a user; may be {@code null}.
     * @return the roles of the role groups in the group claim, sorted.
     */
    public Set<String> rolesOf(final Map<String, Object> claims) {
        if (claims == null) {
            return new TreeSet<>();
        }
        Set<String> roles = mapping.rolesOf(groups(claims.get(groupClaim)));
        log.debug("Role groups mapped. roles={}", roles.size());
        return roles;
    }

    /**
     * @param roles roles of the catalogue; unknown roles are dropped.
     * @return the authorities of the roles, in the order of the roles.
     */
    public Set<GrantedAuthority> authoritiesOf(final Collection<String> roles) {
        Set<GrantedAuthority> result = new LinkedHashSet<>();
        RoleCatalogue catalogue = catalogue();
        catalogue.knownOf(roles)
                .forEach(role -> result.add(new SimpleGrantedAuthority(catalogue.authorityOf(role))));
        return result;
    }

    /**
     * @param authorities the authorities of a login.
     * @return the roles of the role groups of the OAuth2 users among the authorities, sorted.
     */
    public Set<String> rolesOfUsers(final Collection<? extends GrantedAuthority> authorities) {
        Set<String> roles = new TreeSet<>();
        for (GrantedAuthority authority : authorities) {
            if (authority instanceof OAuth2UserAuthority user) {
                roles.addAll(rolesOf(user.getAttributes()));
            }
        }
        return roles;
    }

    private static List<String> groups(final Object claim) {
        if (claim instanceof Collection<?> groups) {
            return groups.stream().filter(Objects::nonNull).map(Object::toString).toList();
        }
        if (claim instanceof String group) {
            return List.of(group);
        }
        return List.of();
    }
}
