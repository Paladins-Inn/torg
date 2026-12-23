/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import de.paladinsinn.torg.dcis.domain.model.UserRole;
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
import java.util.Optional;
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
public class KeycloakGroupAuthoritiesMapper implements GrantedAuthoritiesMapper {
    /** The default claim containing the groups. */
    public static final String DEFAULT_GROUP_CLAIM = "groups";
    /** The prefix of Spring Security roles. */
    public static final String ROLE_PREFIX = "ROLE_";

    private final String groupClaim;
    /**
     * The parent group of the role groups of {@link UserRole} in strict mode (empty for top-level groups);
     * {@code null} in the lenient mode, which maps the last segment of every group path.
     */
    private final String roleGroupParent;

    /** Uses the {@value #DEFAULT_GROUP_CLAIM} claim. */
    // Explicit constructor: it delegates with the default group claim.
    public KeycloakGroupAuthoritiesMapper() {
        this(DEFAULT_GROUP_CLAIM);
    }

    /**
     * Lenient mode: the last segment of every group path becomes a role.
     *
     * @param groupClaim the claim containing the groups.
     */
    // Explicit constructor: it sets the lenient mode (no role group parent) next to the null check.
    public KeycloakGroupAuthoritiesMapper(final String groupClaim) {
        this.groupClaim = Objects.requireNonNull(groupClaim, "groupClaim");
        this.roleGroupParent = null;
    }

    /**
     * Strict mode (ADR-056): a group named like a role of a user profile ({@link UserRole}, for example {@code admin})
     * counts only at its exact path {@link #rolePath(String, UserRole)}; the same name at another path, for example
     * {@code /some-team/admin}, or without path ({@code admin}) is ignored. Other groups keep the rule of the last
     * segment.
     *
     * @param groupClaim      the claim containing the groups.
     * @param roleGroupParent the parent group of the role groups; {@code null} or blank for top-level groups.
     */
    // Explicit constructor: it normalizes the role group parent before storing it.
    public KeycloakGroupAuthoritiesMapper(final String groupClaim, final String roleGroupParent) {
        this.groupClaim = Objects.requireNonNull(groupClaim, "groupClaim");
        this.roleGroupParent = normalizedParent(roleGroupParent);
    }

    /**
     * @param roleGroupParent the parent group of the role groups; {@code null} or blank for top-level groups.
     * @param role            the role.
     * @return the exact path of the group of the role at the identity provider, for example {@code /admin} or
     *         {@code /delphi-council/admin}.
     */
    public static String rolePath(final String roleGroupParent, final UserRole role) {
        String parent = normalizedParent(roleGroupParent);
        return (parent.isEmpty() ? "" : "/" + parent) + "/" + role.getGroup();
    }

    /**
     * @param roleGroupParent the parent group of the role groups; {@code null} or blank for top-level groups.
     * @param group           the full path of a group, for example {@code /admin}.
     * @return the role whose group is exactly this group; empty for other groups, for role names at other paths, and
     *         for a group name without path: Keycloak sends a name without path also for a nested group when the
     *         group mapper has "Full group path" off, so a bare name never grants a role (ADR-056).
     */
    public static Optional<UserRole> roleOf(final String roleGroupParent, final String group) {
        String path = group.trim();
        if (!path.startsWith("/")) {
            return Optional.empty();
        }
        return UserRole.of(path.substring(path.lastIndexOf('/') + 1))
                .filter(role -> rolePath(roleGroupParent, role).equalsIgnoreCase(path));
    }

    /** Strips blanks and the slashes at both ends, without a regular expression and without nullable helpers. */
    private static String normalizedParent(final String parent) {
        if (parent == null) {
            return "";
        }
        String trimmed = parent.trim();
        int start = 0;
        int end = trimmed.length();
        while (start < end && trimmed.charAt(start) == '/') {
            start++;
        }
        while (end > start && trimmed.charAt(end - 1) == '/') {
            end--;
        }
        return trimmed.substring(start, end);
    }

    @Override
    public Collection<? extends GrantedAuthority> mapAuthorities(final Collection<? extends GrantedAuthority> authorities) {
        Set<GrantedAuthority> result = new LinkedHashSet<>(authorities);
        for (GrantedAuthority authority : authorities) {
            if (authority instanceof OAuth2UserAuthority userAuthority) {
                groups(userAuthority.getAttributes().get(groupClaim)).stream()
                        .map(this::toRole)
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

    private String toRole(final String group) {
        String name = group.substring(group.lastIndexOf('/') + 1).trim().toUpperCase(Locale.ROOT);
        if (roleGroupParent != null && UserRole.of(name).isPresent()
                && roleOf(roleGroupParent, group).isEmpty()) {
            log.debug("Role group ignored: not at the exact path of the role. role={}", name);
            return "";
        }
        return name;
    }
}
