/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The one change of history entries that ADR-053 allows: before the profile of the owner of a data object is purged
 * (ADR-041, ADR-064), every entry of
 * the object that the former owner wrote loses its creator, so it belongs to the organisation, and gets a neutral
 * text.
 *
 * @param ownerType     the kind of the data object.
 * @param ownerId       the id of the data object.
 * @param formerCreator the id of the user profile of the former owner whose entries are rewritten.
 * @param data          the new text of the entries.
 * @param modified      the time of the pseudonymization.
 */
public record HistoryPseudonymization(
        HistoryOwnerType ownerType,
        UUID ownerId,
        UUID formerCreator,
        String data,
        OffsetDateTime modified
) {
}
