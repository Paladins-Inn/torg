/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Translates the authentication of a request into the editor of the use cases (ADR-065): {@code ROLE_EDITOR} edits
 * every faction, {@code ROLE_EDITOR_<faction-slug>} one faction of the catalogue. Both come from the role catalogue of
 * {@code torg-security}: the fixed role {@value #EDITOR_ROLE} and the scoped family {@value #EDITOR_ROLE}. A user
 * profile with an inactive profile authority edits nothing, even if a faction authority is left.
 */
public class EditorCallerFactory {
    /** The fixed role and the scoped family of the editors in the role catalogue of {@code torg-security}. */
    public static final String EDITOR_ROLE = "editor";
    /** The authority of an editor of all factions (group {@code /<parent>/editor}). */
    public static final String ALL_FACTIONS = "ROLE_EDITOR";
    /** The prefix of the authority of an editor of one faction, followed by the slug. */
    public static final String FACTION_PREFIX = "ROLE_EDITOR_";

    private final FactionCatalogue factions;

    /**
     * @param factions the faction catalogue.
     */
    public EditorCallerFactory(final FactionCatalogue factions) {
        this.factions = Objects.requireNonNull(factions, "factions");
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return the editor; without editor roles one who edits no faction.
     */
    public EditorCaller from(final Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return new EditorCaller(null, false, Set.of());
        }
        boolean all = false;
        boolean inactive = false;
        UUID profile = null;
        Set<String> scoped = new LinkedHashSet<>();
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            String name = Objects.toString(authority.getAuthority(), "");
            if (authority instanceof UserProfileAuthority user) {
                profile = user.profileId();
                inactive = !user.active();
            } else if (ALL_FACTIONS.equals(name)) {
                all = true;
            } else if (name.startsWith(FACTION_PREFIX) && factions.contains(name.substring(FACTION_PREFIX.length()))) {
                scoped.add(name.substring(FACTION_PREFIX.length()));
            }
        }
        if (inactive) {
            return new EditorCaller(profile, false, Set.of());
        }
        return new EditorCaller(profile, all, scoped);
    }
}
