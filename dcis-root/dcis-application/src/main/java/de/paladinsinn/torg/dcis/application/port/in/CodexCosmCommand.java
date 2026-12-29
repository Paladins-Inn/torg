/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Cosm;

/** Driving port: takes over the cosms of the Torg Codex, which leads them (ADR-003, ADR-043). */
public interface CodexCosmCommand {
    /**
     * Creates, changes, or deletes a cosm. An older revision than the stored one changes nothing. A cosm whose slug
     * belongs to another ID, and a cosm with invalid data, is refused and logged.
     *
     * @param source  the state of the cosm with its revision; its field {@code deleted} is ignored.
     * @param deleted whether the Torg Codex deleted the cosm.
     */
    void takeOver(Cosm source, boolean deleted);
}
