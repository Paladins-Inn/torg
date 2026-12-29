/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.codex.application.port.out.CatalogRepeatPermissionPort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Lets the chief editors and the administrators send the factions and cosms again (ADR-025). The action shows and
 * changes no record, so an administrator needs no editorial role for it.
 */
@Component
public class ProfileCatalogRepeatPermission implements CatalogRepeatPermissionPort {
    @Override
    public Optional<UUID> permittedCaller() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return permitted(authentication) ? CodexSignIns.profileId(authentication) : Optional.empty();
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return whether the caller has the role {@code chief-editor} or {@code admin}.
     */
    public static boolean permitted(final Authentication authentication) {
        return CodexSignIns.chiefEditor(authentication) || CodexSignIns.admin(authentication);
    }
}
