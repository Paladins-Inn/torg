/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One entry of the history of a data object (ADR-053), the shared schema {@code HistoryEntry} of the contract.
 *
 * @param id          the id.
 * @param type        the type slug: {@code public}, {@code private}, or {@code secret}.
 * @param creator     the id of the user profile of the user who wrote the entry; only present for ADMIN, JUDGE, ORGA,
 *                    the user who controls the data object, and the creator of the entry (ADR-053), and absent for an
 *                    entry of the organisation.
 * @param creatorName the name of that user profile, with the same visibility as {@code creator}.
 * @param data        the text of the entry.
 * @param created     when the entry was written.
 * @param modified    equal to {@code created}, unless the pseudonymization of the operative rewrote the entry.
 * @param deleted     when the entry was deleted; only present for deleted entries.
 * @param hasChanges  whether the change log knows what the action changed (ADR-066): the sub-resource {@code changes} of the
 *                    entry then answers.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record HistoryEntryDto(
        UUID id,
        String type,
        UUID creator,
        String creatorName,
        String data,
        OffsetDateTime created,
        OffsetDateTime modified,
        OffsetDateTime deleted,
        boolean hasChanges
) {
}
