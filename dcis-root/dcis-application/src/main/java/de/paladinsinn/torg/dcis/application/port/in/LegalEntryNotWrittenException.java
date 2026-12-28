/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import lombok.Getter;

import java.util.UUID;

/**
 * A legal entry of the history cannot be written, so the action does not take place (ADR-053). The message names the data
 * object by its id only.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Getter
public class LegalEntryNotWrittenException extends RuntimeException {
    /** The kind of the data object. */
    private final HistoryOwnerType ownerType;
    /** The id of the data object. */
    private final UUID ownerId;

    /**
     * @param ownerType the kind of the data object.
     * @param ownerId   the id of the data object.
     * @param cause     why the entry cannot be written.
     */
    public LegalEntryNotWrittenException(final HistoryOwnerType ownerType, final UUID ownerId, final Throwable cause) {
        super("The legal history entry of the " + ownerType.getSlug() + " " + ownerId + " cannot be written.", cause);
        this.ownerType = ownerType;
        this.ownerId = ownerId;
    }
}
