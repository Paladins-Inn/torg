/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.codex;

/** An event of a cosm of the Torg Codex. */
public sealed interface CodexCosmEvent permits CosmCreatedV1, CosmUpdatedV1, CosmDeletedV1 {
    /**
     * @return the public state of the cosm.
     */
    CosmData data();

    /**
     * @return whether the Torg Codex deleted the cosm.
     */
    default boolean deleted() {
        return false;
    }
}
