/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.CodexFaction;
import de.paladinsinn.torg.dcis.domain.model.Faction;

import java.util.Optional;

/** Driving port: takes over the factions of the Torg Codex, which leads them (ADR-003, ADR-043). */
public interface CodexFactionCommand {
    /**
     * Creates, changes, withdraws, or deletes a faction by its ID. An older revision than the stored one changes
     * nothing. The same revision changes only what differs. A faction whose slug belongs to another ID, and a faction with
     * invalid data, is refused and logged. The XP account and the references to the faction stay. The history entry and
     * the revision of the change log name no user.
     *
     * @param source the state of the faction.
     * @return the stored faction, whose images may follow; empty for a refused, outdated, or deleted one.
     * @throws UnknownCosmException if the DCIS does not know the cosm of the faction yet.
     */
    Optional<Faction> takeOver(CodexFaction source);
}
