/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

/**
 * An arbitration in a list (ADR-060). All timestamps are UTC.
 *
 * @param id         the id.
 * @param name       the name.
 * @param subject    what the arbitration is about.
 * @param judge      the user profile of the preceding judge, if one is assigned.
 * @param judgeName  the name of the preceding judge, if known.
 * @param concluded  whether the arbitration has a judgment.
 * @param created    when the arbitration was started.
 * @param modified   when the arbitration was changed last.
 * @param deleted    whether the arbitration is deleted.
 * @param deletedAt  when the arbitration was deleted; only for deleted arbitrations.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ArbitrationSummaryDto(
        UUID id,
        String name,
        ArbitrationSubjectDto subject,
        UUID judge,
        String judgeName,
        boolean concluded,
        Instant created,
        Instant modified,
        boolean deleted,
        Instant deletedAt
) {
}
