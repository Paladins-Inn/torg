/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Maps the Keycloak group claim of the OIDC login to Spring Security roles (RBAC, ADR-007).
 *
 * <p>A group {@code player} or {@code /delphi-council/player} becomes the authority {@code ROLE_PLAYER}.
 * This replaces the former {@code kp.security.keycloak.group-authority-mapper.role-attribute: groups} setting
 * of the legacy DCIS operatives service.</p>
 *
 * @author klenkes74
 * @since 1.0.0
 */
@Slf4j
public final class KeycloakGroupAuthoritiesMapper implements GrantedAuthoritiesMapper {
    /** The default claim containing the groups. */
    public static final String DEFAULT_GROUP_CLAIM = "groups";
    /** The prefix of Spring Security roles. */
    public static final String ROLE_PREFIX = "ROLE_";

    private final String groupClaim;

    /** Uses the {@value #DEFAULT_GROUP_CLAIM} claim. */
    public KeycloakGroupAuthoritiesMapper() {
        this(DEFAULT_GROUP_CLAIM);
    }

    /**
     * @param groupClaim the claim containing the groups.
     */
    public KeycloakGroupAuthoritiesMapper(final String groupClaim) {
        this.groupClaim = Objects.requireNonNull(groupClaim, "groupClaim");
    }

    @Override
    public Collection<? extends GrantedAuthority> mapAuthorities(final Collection<? extends GrantedAuthority> authorities) {
        Set<GrantedAuthority> result = new LinkedHashSet<>(authorities);
        for (GrantedAuthority authority : authorities) {
            if (authority instanceof OAuth2UserAuthority userAuthority) {
                groups(userAuthority.getAttributes().get(groupClaim)).stream()
                        .map(KeycloakGroupAuthoritiesMapper::toRole)
                        .filter(role -> !role.isEmpty())
                        .map(role -> new SimpleGrantedAuthority(ROLE_PREFIX + role))
                        .forEach(result::add);
            }
        }
        log.debug("Mapped authorities. count={}", result.size());
        return Set.copyOf(result);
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

    private static String toRole(final String group) {
        String name = group.substring(group.lastIndexOf('/') + 1).trim();
        return name.toUpperCase(Locale.ROOT);
    }
}
