/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.codex.application.port.out.EditorialActorPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The editorial grants of the caller from the roles of its user profile (ADR-025, ADR-064): the role
 * {@code chief-editor} ({@code ROLE_CHIEF_EDITOR}) covers every record, an editor exactly the publications of its
 * {@code ROLE_EDITOR_<codex-id>} roles, for reading and writing. The roles come from the Keycloak groups of the sign-in
 * (closed list of torg-security). The id of the user profile is the editor id of the audit.
 *
 * <p>Only a profile credential counts: an OIDC sign-in, a bearer token, or a profile API key with a user profile. A
 * DriveThruRPG sign-in never gets editorial grants, and the reader ownership {@code ROLE_<codex-id>} never counts as an
 * editorial grant.</p>
 */
public class ProfileEditorialPermissions implements EditorialPermissionsPort, EditorialActorPort {

    @Override
    public Optional<UUID> currentEditor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return eligible(authentication) ? CodexSignIns.profileId(authentication) : Optional.empty();
    }

    /** The groups grant reading and writing alike. */
    @Override
    public EditorialScope.Grants current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!eligible(authentication)) {
            throw denied();
        }
        if (CodexSignIns.chiefEditor(authentication)) {
            return new EditorialScope.Grants(true, Set.of());
        }
        return new EditorialScope.Grants(false, authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a != null && a.startsWith(CodexRoles.EDITOR_PREFIX))
                .map(a -> a.substring(CodexRoles.EDITOR_PREFIX.length()))
                .filter(id -> !id.isEmpty())
                .collect(Collectors.toUnmodifiableSet()));
    }

    private static boolean eligible(final Authentication authentication) {
        return CodexSignIns.editorial(authentication);
    }

    static AccessDeniedException denied() {
        return new AccessDeniedException("Editorial access denied");
    }
}
