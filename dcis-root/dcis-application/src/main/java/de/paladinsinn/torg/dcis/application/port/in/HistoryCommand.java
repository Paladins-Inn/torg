/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;

/**
 * Driving port: adding manual entries to the history of a data object (ADR-053).
 */
public interface HistoryCommand {
    /**
     * Adds a manual entry; the caller is its creator.
     *
     * <ul>
     *     <li>{@code JUDGE} and {@code ADMIN} add entries of every type.</li>
     *     <li>{@code ORGA} adds {@code private} and {@code secret} entries.</li>
     *     <li>{@code HANDLER} adds {@code public} and {@code private} entries.</li>
     *     <li>Everyone else, the owner of an operative included, adds none.</li>
     * </ul>
     *
     * @param owner  the data object; the caller must be allowed to see it.
     * @param type   the type of the entry.
     * @param data   the text of the entry.
     * @param caller the user who adds the entry.
     * @return the stored entry.
     * @throws OperativeAccessDeniedException if the caller may not add an entry of this type.
     * @throws InvalidOperativeException      if the type or the text is missing, or the text is too long.
     */
    HistoryEntry add(HistoryOwner owner, HistoryType type, String data, OperativeCaller caller);
}
