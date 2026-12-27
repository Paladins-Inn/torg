/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.util.Set;
import java.util.UUID;

/**
 * The editor who calls a use case, with the factions of the editor roles (ADR-065): the group {@code /cen/editor}
 * makes an editor of all factions, the group {@code /cen/editor/<faction-slug>} an editor of one faction.
 *
 * @param profileId    the id of the user profile of the editor, or {@code null} if the profile is unknown.
 * @param allFactions  whether the editor edits every faction.
 * @param factions     the factions of the editor besides {@code allFactions}.
 */
public record EditorCaller(UUID profileId, boolean allFactions, Set<String> factions) {
    /**
     * Copies the factions.
     */
    public EditorCaller {
        factions = factions == null ? Set.of() : Set.copyOf(factions);
    }

    /**
     * @param faction the slug of a faction.
     * @return {@code true} if the editor edits the faction.
     */
    public boolean mayEdit(final String faction) {
        return allFactions || factions.contains(faction);
    }

    /**
     * @return {@code true} if the caller edits at least one faction.
     */
    public boolean isEditor() {
        return allFactions || !factions.isEmpty();
    }
}
