/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

/**
 * Where the cosm, the system name, or the description of a faction comes from (ADR-043). The Torg Codex hides these fields
 * while the faction belongs to a publication that anonymous readers do not see. Only the source tells whether the DCIS got
 * the value from there and has to hide it too.
 *
 * @author klenkes74
 * @since 4.4.0
 */
public enum FactionFieldSource {
    /** The value is of the DCIS, from its data load or its own form; an event that hides the field leaves it. */
    DCIS,
    /** The Torg Codex sent the value while the faction was free; the next event that hides the field withholds it. */
    CODEX,
    /** The Torg Codex sent a value earlier and hides it now, so neither the faction nor its history shows it. */
    WITHHELD
}
