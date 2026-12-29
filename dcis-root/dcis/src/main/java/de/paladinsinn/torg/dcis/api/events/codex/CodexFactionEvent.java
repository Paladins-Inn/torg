/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.codex;

/** An event of a faction of the Torg Codex. */
public sealed interface CodexFactionEvent permits FactionCreatedV1, FactionUpdatedV1, FactionDeletedV1 {
    /**
     * @return the public state of the faction.
     */
    FactionData data();

    /**
     * @return whether the Torg Codex deleted the faction.
     */
    default boolean deleted() {
        return false;
    }
}
