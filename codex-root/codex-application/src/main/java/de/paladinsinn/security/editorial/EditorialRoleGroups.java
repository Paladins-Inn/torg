/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Maps the Keycloak groups of a token to the editorial roles (ADR-025). Only two exact group paths below the parent
 * group count: {@code /<parent>/chief-editor} grants {@code ROLE_CHIEF_EDITOR}, and {@code /<parent>/editors/<codex-id>}
 * grants {@code ROLE_EDITOR_<codex-id>}. A group name without path, the same names at another path, deeper groups, and
 * all other claims grant nothing, so the group mapper of the identity provider must send full group paths.
 *
 * @param claim  the claim with the groups; blank means {@value #DEFAULT_CLAIM}.
 * @param parent the parent group of the role groups, without slashes; blank or {@code null} means top-level groups.
 */
record EditorialRoleGroups(String claim, String parent) {
    /** The default claim with the groups. */
    static final String DEFAULT_CLAIM = "groups";
    /** The default parent group of the role groups. */
    static final String DEFAULT_PARENT = "torg-codex";

    private static final String CHIEF_GROUP = "/chief-editor";
    private static final String EDITORS_GROUP = "/editors/";
    private static final String CHIEF = "ROLE_CHIEF_EDITOR";
    private static final String EDITOR = "ROLE_EDITOR_";

    EditorialRoleGroups {
        claim = StringUtils.hasText(claim) ? claim.trim() : DEFAULT_CLAIM;
        parent = normalizedParent(parent);
    }

    /**
     * @param claims the claims of a verified token.
     * @return the editorial roles of its groups, each once, in the order of the groups.
     */
    List<GrantedAuthority> roles(final Map<String, Object> claims) {
        if (!(claims.get(claim) instanceof Collection<?> groups)) {
            return List.of();
        }
        return groups.stream().filter(String.class::isInstance).map(String.class::cast)
                .map(this::role).flatMap(Optional::stream).distinct()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(role)).toList();
    }

    private Optional<String> role(final String group) {
        String base = parent.isEmpty() ? "" : "/" + parent;
        if (group.equals(base + CHIEF_GROUP)) {
            return Optional.of(CHIEF);
        }
        String editors = base + EDITORS_GROUP;
        if (group.startsWith(editors)) {
            String codexId = group.substring(editors.length());
            if (!codexId.isEmpty() && codexId.indexOf('/') < 0) {
                return Optional.of(EDITOR + codexId);
            }
        }
        return Optional.empty();
    }

    /** Strips blanks and the slashes at both ends. */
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
}
