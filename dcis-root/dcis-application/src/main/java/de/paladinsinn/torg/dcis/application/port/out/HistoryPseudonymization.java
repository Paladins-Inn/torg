/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The one change of history entries that ADR-053 allows: when a data object is pseudonymized (ADR-041), every entry of
 * the object that the former owner wrote gets the pseudonym as creator and a neutral text.
 *
 * @param ownerType     the kind of the data object.
 * @param ownerId       the id of the data object.
 * @param formerCreator the former namespace whose entries are rewritten.
 * @param creator       the new creator, the pseudonym namespace.
 * @param data          the new text of the entries.
 * @param modified      the time of the pseudonymization.
 */
public record HistoryPseudonymization(
        HistoryOwnerType ownerType,
        UUID ownerId,
        String formerCreator,
        String creator,
        String data,
        OffsetDateTime modified
) {
}
